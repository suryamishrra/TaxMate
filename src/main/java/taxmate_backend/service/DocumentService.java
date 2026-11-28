package taxmate_backend.service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.apache.hc.client5.http.classic.methods.HttpPost;
import org.apache.hc.client5.http.entity.mime.FileBody;
import org.apache.hc.client5.http.entity.mime.MultipartEntityBuilder;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.apache.hc.client5.http.impl.classic.CloseableHttpResponse;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.http.ContentType;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.core5.http.io.entity.EntityUtils;
import org.apache.hc.core5.util.Timeout;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import taxmate_backend.entity.AppUser;
import taxmate_backend.entity.ApprovedSalarySlip;
import taxmate_backend.entity.TaxDocument;
import taxmate_backend.repository.ApprovedSalarySlipRepository;
import taxmate_backend.repository.DocumentRepository;
import taxmate_backend.dto.DocumentDtos.SalaryReviewRequest;
import taxmate_backend.dto.TaxDtos.FinancialYear;

@Service
public class DocumentService {

    private static final Logger log = LoggerFactory.getLogger(DocumentService.class);
    private static final int SIGNATURE_BYTES = 8;
    @Value("${taxmate.ocr.stale-processing-ms:180000}")
    private long staleProcessingMs = 180000;
    private final java.util.concurrent.ScheduledExecutorService heartbeatExecutor = java.util.concurrent.Executors.newScheduledThreadPool(1, task -> { Thread t = new Thread(task, "ocr-heartbeat"); t.setDaemon(true); return t; });

    @jakarta.annotation.PostConstruct
    void validateRecoverySettings() {
        if (staleProcessingMs < 60000 || staleProcessingMs <= ocrConnectTimeout.toMillis() + ocrResponseTimeout.toMillis())
            throw new IllegalStateException("OCR stale threshold must be at least 60 seconds and exceed connection plus response timeouts");
    }

    @jakarta.annotation.PreDestroy
    void stopHeartbeats() { heartbeatExecutor.shutdownNow(); }

    private void recoverStale(AppUser user) {
        java.time.Instant now = java.time.Instant.now();
        repo.recoverStale(user, now.minusMillis(staleProcessingMs), now);
    }

    private static class UploadTooLargeException extends IOException {
        UploadTooLargeException() {
            super("Document exceeds configured upload limit");
        }
    }

    final DocumentRepository repo;
    final ApprovedSalarySlipRepository approvedSalarySlips;
    final Path storage;
    final ObjectMapper json;
    final String ocrUrl;
    final long maxUploadBytes;
    final Duration ocrConnectTimeout;
    final Duration ocrResponseTimeout;

    private static final Set<String> TYPES = Set.of(
            "application/pdf",
            "image/jpeg",
            "image/png"
    );

    public DocumentService(
            DocumentRepository r,
            ApprovedSalarySlipRepository approvedSalarySlips,
            @Value("${taxmate.storage.path}") String dir,
            ObjectMapper j,
            @Value("${taxmate.ocr.url:http://localhost:8000}") String ocrUrl,
            @Value("${taxmate.upload.max-bytes:10485760}") long maxUploadBytes,
            @Value("${taxmate.ocr.connect-timeout-ms:3000}") long ocrConnectTimeoutMs,
            @Value("${taxmate.ocr.response-timeout-ms:30000}") long ocrResponseTimeoutMs
    ) throws IOException {

        repo = r;
        this.approvedSalarySlips = approvedSalarySlips;
        json = j;
        this.ocrUrl = ocrUrl;
        if (maxUploadBytes <= 0 || ocrConnectTimeoutMs <= 0 || ocrResponseTimeoutMs <= 0) {
            throw new IllegalArgumentException("Document and OCR timeout limits must be positive");
        }
        this.maxUploadBytes = maxUploadBytes;
        ocrConnectTimeout = Duration.ofMillis(ocrConnectTimeoutMs);
        ocrResponseTimeout = Duration.ofMillis(ocrResponseTimeoutMs);

        storage = Paths
                .get(dir)
                .toAbsolutePath()
                .normalize();

        Files.createDirectories(storage);
    }

    // =========================================================
    // UPLOAD DOCUMENT
    // =========================================================

    public TaxDocument upload(
            AppUser u,
            String type,
            MultipartFile f
    ) {

        if (f.isEmpty()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Upload a non-empty PDF, JPEG, or PNG document"
            );
        }

        if (f.getSize() > maxUploadBytes) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Document exceeds the maximum upload size");
        }

        String detectedContentType;
        try {
            detectedContentType = detectContentType(f);
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read uploaded document");
        }

        if (detectedContentType == null || !TYPES.contains(detectedContentType)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported document content. Upload a valid PDF, JPEG, or PNG file"
            );
        }

        String declaredContentType = f.getContentType();
        if (declaredContentType != null && !declaredContentType.isBlank()
                && !detectedContentType.equalsIgnoreCase(declaredContentType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Document type does not match its content");
        }

        String safe = UUID.randomUUID() + extensionFor(detectedContentType);
        Path destination = storage.resolve(safe).normalize();
        if (!destination.startsWith(storage)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid document storage path");
        }

        try {
            copyWithLimit(f.getInputStream(), destination);
        } catch (UploadTooLargeException e) {
            try {
                Files.deleteIfExists(destination);
            } catch (IOException ignored) {
                log.warn("Could not remove incomplete document upload");
            }
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Document exceeds the maximum upload size");
        } catch (IOException e) {
            try {
                Files.deleteIfExists(destination);
            } catch (IOException ignored) {
                log.warn("Could not remove incomplete document upload");
            }
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not store document");
        }

        return repo.save(
                new TaxDocument(
                        u,
                        Optional.ofNullable(f.getOriginalFilename())
                                .orElse("document"),
                        safe,
                        type,
                        detectedContentType,
                        f.getSize()
                )
        );
    }

    // =========================================================
    // FILE EXTENSION
    // =========================================================

    private String detectContentType(MultipartFile file) throws IOException {
        byte[] header = new byte[SIGNATURE_BYTES];
        int read;
        try (InputStream input = file.getInputStream()) {
            read = input.read(header);
        }
        if (read >= 5 && header[0] == '%' && header[1] == 'P' && header[2] == 'D'
                && header[3] == 'F' && header[4] == '-') {
            return "application/pdf";
        }
        if (read >= 8 && header[0] == (byte) 0x89 && header[1] == 'P' && header[2] == 'N'
                && header[3] == 'G' && header[4] == 0x0D && header[5] == 0x0A
                && header[6] == 0x1A && header[7] == 0x0A) {
            return "image/png";
        }
        if (read >= 3 && header[0] == (byte) 0xFF && header[1] == (byte) 0xD8
                && header[2] == (byte) 0xFF) {
            return "image/jpeg";
        }
        return null;
    }

    private String extensionFor(String contentType) {
        return switch (contentType) {
            case "application/pdf" -> ".pdf";
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            default -> throw new IllegalArgumentException("Unsupported content type");
        };
    }

    private void copyWithLimit(InputStream input, Path destination) throws IOException {
        long copied = 0;
        byte[] buffer = new byte[8192];
        try (InputStream source = input; OutputStream output = Files.newOutputStream(destination)) {
            int read;
            while ((read = source.read(buffer)) != -1) {
                copied += read;
                if (copied > maxUploadBytes) {
                    throw new UploadTooLargeException();
                }
                output.write(buffer, 0, read);
            }
        }
    }

    // =========================================================
    // LIST DOCUMENTS
    // =========================================================

    public java.util.Map<String,Object> recentMetadataPage(AppUser user, int page) {
        recoverStale(user);
        var items=repo.recentMetadata(user, org.springframework.data.domain.PageRequest.of(page,5));
        boolean hasNext=items.size()==5 && !repo.recentMetadata(user, org.springframework.data.domain.PageRequest.of(page+1,5)).isEmpty();
        return java.util.Map.of("items",items,"page",page,"hasNext",hasNext);
    }

    public List<TaxDocument> list(AppUser u) {

        recoverStale(u);
        return repo.findByUserOrderByUploadedAtDesc(u);
    }

    // =========================================================
    // FIND DOCUMENT
    // =========================================================

    public TaxDocument find(
            AppUser u,
            Long id
    ) {

        return repo.findByIdAndUser(id, u)
                .filter(d -> !"DELETING".equals(d.getExtractionStatus()))
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Document not found"
                        )
                );
    }

    // =========================================================
    // GET STORED FILE
    // =========================================================

    public Resource file(
            AppUser u,
            Long id
    ) {

        return new FileSystemResource(
                storage.resolve(
                        find(u, id).getStoredName()
                )
        );
    }

    // =========================================================
    // OCR EXTRACTION
    // =========================================================

    public TaxDocument extract(
            AppUser u,
            Long id
    ) {

        recoverStale(u);
        String attempt = UUID.randomUUID().toString();
        if (repo.claimOcr(id, u, java.time.Instant.now(), attempt) == 0) {
            find(u, id);
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Document cannot be processed in its current state");
        }
        TaxDocument d = find(u, id);
        var heartbeat = heartbeatExecutor.scheduleWithFixedDelay(() -> {
            try { repo.heartbeat(id, attempt, java.time.Instant.now()); }
            catch (Exception e) { log.warn("OCR heartbeat failed for document id {}", id); }
        }, 10, 10, java.util.concurrent.TimeUnit.SECONDS);

        Path documentPath = storage.resolve(
                d.getStoredName()
        );

        try {

            // -------------------------------------------------
            // Check file exists
            // -------------------------------------------------

            if (!Files.exists(documentPath)) {

                throw new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Stored document file not found"
                );
            }

            // -------------------------------------------------
            // Prepare file information
            // -------------------------------------------------

            String contentType = d.getContentType();

            if (contentType == null || contentType.isBlank()) {
                contentType = "application/octet-stream";
            }

            String originalName = d.getOriginalName();

            if (originalName == null || originalName.isBlank()) {
                originalName = "document";
            }

            // -------------------------------------------------
            // Build proper multipart/form-data request
            // -------------------------------------------------

            ContentType fileContentType;

            try {
                fileContentType = ContentType.parse(contentType);
            } catch (Exception e) {
                fileContentType = ContentType.APPLICATION_OCTET_STREAM;
            }

            FileBody fileBody = new FileBody(
                    documentPath.toFile(),
                    fileContentType,
                    originalName
            );

            var multipartEntity = MultipartEntityBuilder
                    .create()
                    .addPart("file", fileBody)
                    .build();

            // -------------------------------------------------
            // OCR endpoint
            // -------------------------------------------------

            String endpoint = ocrUrl.endsWith("/")
                    ? ocrUrl + "extract"
                    : ocrUrl + "/extract";

            HttpPost request = new HttpPost(endpoint);

            request.setEntity(multipartEntity);

            // -------------------------------------------------
            // Send request
            // -------------------------------------------------

            String response;

            RequestConfig requestConfig = RequestConfig.custom()
                    .setConnectTimeout(Timeout.of(ocrConnectTimeout))
                    .setResponseTimeout(Timeout.of(ocrResponseTimeout))
                    .build();

            try (CloseableHttpClient httpClient = HttpClients.custom()
                         .setDefaultRequestConfig(requestConfig)
                         .build();

                 CloseableHttpResponse httpResponse =
                         httpClient.execute(request)) {

                int statusCode =
                        httpResponse.getCode();

                response =
                        httpResponse.getEntity() != null
                                ? EntityUtils.toString(
                                        httpResponse.getEntity()
                                )
                                : "";

                // -------------------------------------------------
                // Handle FastAPI errors
                // -------------------------------------------------

                if (statusCode == 400 || statusCode == 413 || statusCode == 415 || statusCode == 422) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "The document could not be read. Check that it is valid and supported.");
                }
                if (statusCode < 200 || statusCode >= 300) {

                    throw new IllegalStateException(
                            "OCR service returned HTTP " + statusCode
                    );
                }
            }

            // -------------------------------------------------
            // Validate response
            // -------------------------------------------------

            if (response == null || response.isBlank()) {

                throw new IllegalStateException(
                        "OCR service returned an empty response"
                );
            }

            // -------------------------------------------------
            // Parse OCR JSON
            // -------------------------------------------------

            JsonNode root =
                    json.readTree(response);

            if (!root.isObject() || !root.path("fields").isObject() || !root.path("text").isTextual()
                    || !root.path("status").isTextual() || !root.path("confidence").isNumber()) {
                throw new IllegalStateException("Invalid OCR response");
            }
            String status = root.path("status").asText();
            if (!status.equalsIgnoreCase("review_required") && !status.equalsIgnoreCase("completed"))
                throw new IllegalStateException("Unexpected OCR status");

            double confidence =
                    root.path("confidence")
                            .asDouble(0);

            // -------------------------------------------------
            // Prepare extraction JSON for database
            // -------------------------------------------------

            Map<String, Object> extraction =
                    new LinkedHashMap<>();

            extraction.put(
                    "documentType",
                    d.getType()
            );

            extraction.put(
                    "confidence",
                    confidence
            );

            extraction.put(
                    "fields",
                    root.path("fields")
            );

            extraction.put(
                    "text",
                    root.path("text")
                            .asText("")
            );

            extraction.put(
                    "message",
                    root.path("message")
                            .asText(
                                    "Verify extracted values before tax calculation."
                            )
            );

            // -------------------------------------------------
            // Save extraction result
            // -------------------------------------------------

            if (repo.finishOcr(id, u, attempt, json.writeValueAsString(extraction), response, java.time.Instant.now()) == 0)
                throw new ResponseStatusException(HttpStatus.CONFLICT, "OCR attempt is no longer active. Please refresh.");
            return find(u, id);
        } catch (ResponseStatusException e) {
            repo.failOcr(id, u, attempt, "The document could not be processed. Please check it and retry.", java.time.Instant.now());
            throw e;
        } catch (Exception e) {
            log.warn("OCR processing failed for document id {} ({})", id, e.getClass().getSimpleName());
            repo.failOcr(id, u, attempt, "OCR could not complete. Please retry later.", java.time.Instant.now());
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "OCR could not complete. Please retry later.");
        } finally {
            heartbeat.cancel(false);
        }
    }

    @Transactional
    public ApprovedSalarySlip approveSalaryReview(AppUser user, Long id, SalaryReviewRequest review) {
        TaxDocument document = lockActive(user, id);
        if (!"REVIEW_REQUIRED".equals(document.getExtractionStatus()) && !"APPROVED".equals(document.getExtractionStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Run OCR successfully and review its results before approval");
        }
        String pan = normalize(review.pan());
        String financialYear = normalize(review.financialYear());
        if (financialYear != null) financialYear = financialYear.replace('/', '-');
        final String approvedPan = pan;
        final String approvedFinancialYear = financialYear;
        ApprovedSalarySlip approved = approvedSalarySlips.findByDocument(document)
                .orElseGet(() -> new ApprovedSalarySlip(document, user, approvedPan, approvedFinancialYear,
                        review.grossSalary(), review.basicSalary(), review.netSalary()));
        if (approved.getId() != null) approved.update(approvedPan, approvedFinancialYear, review.grossSalary(), review.basicSalary(), review.netSalary());
        document.markApproved();
        repo.save(document);
        return approvedSalarySlips.save(approved);
    }

    @Transactional
    public TaxDocument rejectReview(AppUser user, Long id) {
        TaxDocument document = lockActive(user, id);
        if (!"REVIEW_REQUIRED".equals(document.getExtractionStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only completed OCR results can be rejected");
        }
        document.markRejected();
        return repo.save(document);
    }

    public TaxDocument lockActive(AppUser user, Long id) {
        return repo.lockByIdAndUser(id, user).filter(d -> !"DELETING".equals(d.getExtractionStatus()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
    }

    public void delete(AppUser user, Long id, DocumentDeletionService deletion) {
        if (repo.claimDeletion(id, user) == 0) {
            TaxDocument document = repo.findByIdAndUser(id, user)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
            if (!"DELETING".equals(document.getExtractionStatus())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Document is currently processing");
            }
        }
        deletion.cleanup(user, id);
    }

    public List<ApprovedSalarySlip> approvedSalarySlips(AppUser user) { return approvedSalarySlips.findAllOwned(user); }

    public Optional<ApprovedSalarySlip> approvedSalarySlip(AppUser user, Long id) {
        return approvedSalarySlips.findByDocument(find(user, id));
    }

    /** Returns the user-approved annual salary only; raw OCR and draft/rejected values are never considered. */
    public java.math.BigDecimal approvedAnnualSalaryForCalculation(AppUser user, Long id, FinancialYear financialYear) {
        TaxDocument document = lockActive(user, id);
        if (!"APPROVED".equals(document.getExtractionStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only an approved salary review can be used for tax calculation");
        }
        ApprovedSalarySlip approved = approvedSalarySlips.findByDocument(document)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Approved salary data is unavailable"));
        if (!sameUser(approved.getApprovedBy(), user) || !sameUser(approved.getDocument().getUser(), user)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found");
        }
        if (approved.getFinancialYear() == null || !"2025-2026".equals(approved.getFinancialYear())
                || financialYear != FinancialYear.FY_2025_26) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Approved salary financial year does not match the calculation year");
        }
        if (approved.getGrossSalary() == null || approved.getGrossSalary().signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Approved annual gross salary is required for tax calculation");
        }
        return approved.getGrossSalary();
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) return null;
        return value.trim().toUpperCase();
    }

    private boolean sameUser(AppUser first, AppUser second) {
        if (first.getId() != null && second.getId() != null) return first.getId().equals(second.getId());
        return first.getEmail().equalsIgnoreCase(second.getEmail());
    }
}
