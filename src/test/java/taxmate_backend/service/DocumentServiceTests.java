package taxmate_backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.ObjectMapper;

import taxmate_backend.entity.AppUser;
import taxmate_backend.entity.TaxDocument;
import taxmate_backend.repository.DocumentRepository;
import taxmate_backend.repository.ApprovedSalarySlipRepository;
import taxmate_backend.entity.ApprovedSalarySlip;
import taxmate_backend.dto.DocumentDtos.SalaryReviewRequest;
import taxmate_backend.dto.TaxDtos.FinancialYear;

class DocumentServiceTests {

    @TempDir
    Path temporaryDirectory;

    @Test
    void acceptsPdfWithMatchingSignatureAndDeclaredType() throws Exception {
        DocumentRepository repository = savingRepository();
        DocumentService service = service(repository, 100);
        MockMultipartFile file = new MockMultipartFile("file", "slip.pdf", "application/pdf",
                "%PDF-1.7".getBytes());

        TaxDocument saved = service.upload(user(), "Salary Slip", file);

        assertEquals("application/pdf", saved.getContentType());
        assertEquals(".pdf", saved.getStoredName().substring(saved.getStoredName().lastIndexOf('.')));
        org.junit.jupiter.api.Assertions.assertTrue(Files.exists(temporaryDirectory.resolve(saved.getStoredName())));
    }

    @Test
    void rejectsMismatchedDeclaredContentType() throws Exception {
        DocumentService service = service(savingRepository(), 100);
        MockMultipartFile file = new MockMultipartFile("file", "slip.png", "image/png",
                "%PDF-1.7".getBytes());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.upload(user(), "Tax Document", file));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void rejectsContentWithoutSupportedSignature() throws Exception {
        DocumentService service = service(savingRepository(), 100);
        MockMultipartFile file = new MockMultipartFile("file", "slip.pdf", "application/pdf",
                "not-a-pdf".getBytes());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.upload(user(), "Tax Document", file));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
    }

    @Test
    void rejectsOversizedDocumentBeforeStorage() throws Exception {
        DocumentService service = service(savingRepository(), 8);
        MockMultipartFile file = new MockMultipartFile("file", "slip.pdf", "application/pdf",
                "%PDF-1.7-content".getBytes());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.upload(user(), "Tax Document", file));

        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, exception.getStatusCode());
    }

    @Test
    void doesNotResolveAnotherUsersDocument() throws Exception {
        DocumentRepository repository = repositoryReturning(Optional.empty());
        AppUser owner = user();
        DocumentService service = service(repository, 100);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.find(owner, 99L));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void missingStoredFileMarksProcessingFailed() throws Exception {
        AppUser owner = user();
        TaxDocument document = document(owner);
        DocumentService service = service(repositoryReturning(Optional.of(document)), 100);
        ResponseStatusException exception = assertThrows(ResponseStatusException.class, () -> service.extract(owner, 1L));
        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        assertEquals("FAILED", document.getExtractionStatus());
    }

    @Test
    void unavailableOcrServiceMarksDocumentFailed() throws Exception {
        AppUser owner = user();
        TaxDocument document = document(owner);
        Files.writeString(temporaryDirectory.resolve("safe.pdf"), "%PDF-synthetic");
        DocumentService service = new DocumentService(repositoryReturning(Optional.of(document)), approvedRepository(),
                temporaryDirectory.toString(), new ObjectMapper(), "http://127.0.0.1:1", 100, 100, 100);
        assertEquals(HttpStatus.BAD_GATEWAY, assertThrows(ResponseStatusException.class, () -> service.extract(owner, 1L)).getStatusCode());
        assertEquals("FAILED", document.getExtractionStatus());
    }

    @Test
    void malformedResponseHttpFailureAndResponseTimeoutMarkFailed() throws Exception {
        var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        var mode = new java.util.concurrent.atomic.AtomicInteger();
        server.createContext("/extract", exchange -> {
            try {
                if (mode.get() == 2) Thread.sleep(400);
                byte[] bytes = (mode.get() == 0 ? "{}" : "unavailable").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(mode.get() == 1 ? 503 : 200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } catch (Exception ignored) { }
            finally { exchange.close(); }
        });
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; }));
        server.start();
        try {
            for (int scenario = 0; scenario < 3; scenario++) {
                mode.set(scenario);
                AppUser owner = user(); TaxDocument document = document(owner);
                Files.writeString(temporaryDirectory.resolve("safe.pdf"), "%PDF-synthetic");
                DocumentService service = new DocumentService(repositoryReturning(Optional.of(document)), approvedRepository(),
                        temporaryDirectory.toString(), new ObjectMapper(), "http://127.0.0.1:" + server.getAddress().getPort(), 100, 100, 100);
                assertEquals(HttpStatus.BAD_GATEWAY, assertThrows(ResponseStatusException.class, () -> service.extract(owner, 1L)).getStatusCode());
                assertEquals("FAILED", document.getExtractionStatus());
            }
        } finally { server.stop(0); }
    }

    @Test
    void savesOnlyExplicitlyApprovedSalaryValues() throws Exception {
        AppUser owner = user();
        TaxDocument document = new TaxDocument(owner, "slip.pdf", "safe.pdf", "Salary Slip", "application/pdf", 8);
        document.setExtraction("{\"fields\":{\"pan\":\"AAAAA0000A\"}}", "{\"status\":\"review_required\"}", "REVIEW_REQUIRED");
        AtomicReference<ApprovedSalarySlip> saved = new AtomicReference<>();
        DocumentRepository documents = (DocumentRepository) Proxy.newProxyInstance(DocumentRepository.class.getClassLoader(), new Class<?>[] {DocumentRepository.class},
                (proxy, method, args) -> (method.getName().equals("findByIdAndUser") || method.getName().equals("lockByIdAndUser")) ? Optional.of(document) : args[0]);
        ApprovedSalarySlipRepository approved = (ApprovedSalarySlipRepository) Proxy.newProxyInstance(ApprovedSalarySlipRepository.class.getClassLoader(), new Class<?>[] {ApprovedSalarySlipRepository.class},
                (proxy, method, args) -> { if (method.getName().equals("findByDocument")) return Optional.empty(); if (method.getName().equals("save")) { saved.set((ApprovedSalarySlip) args[0]); return args[0]; } throw new UnsupportedOperationException(method.getName()); });
        DocumentService service = new DocumentService(documents, approved, temporaryDirectory.toString(), new ObjectMapper(), "http://localhost:8000", 100, 100, 100);

        service.approveSalaryReview(owner, 7L, new SalaryReviewRequest("AAAAA0000A", "2025/2026", new BigDecimal("100.00"), null, null));

        assertEquals("APPROVED", document.getExtractionStatus());
        assertEquals("2025-2026", saved.get().getFinancialYear());
        assertEquals(new BigDecimal("100.00"), saved.get().getGrossSalary());
    }

    @Test
    void usesOnlyApprovedSalaryForCalculation() throws Exception {
        AppUser owner = user(); TaxDocument document = document(owner); document.markApproved();
        DocumentService service = calculationService(owner, document, new ApprovedSalarySlip(document, owner, null, "2025-2026", new BigDecimal("900000"), null, null));
        assertEquals(new BigDecimal("900000"), service.approvedAnnualSalaryForCalculation(owner, 1L, FinancialYear.FY_2025_26));
    }

    @Test
    void rejectsUnapprovedAndRejectedDocumentsForCalculation() throws Exception {
        AppUser owner = user(); TaxDocument draft = document(owner); draft.setExtraction("{}", "{}", "REVIEW_REQUIRED");
        DocumentService draftService = calculationService(owner, draft, new ApprovedSalarySlip(draft, owner, null, "2025-2026", BigDecimal.ONE, null, null));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () -> draftService.approvedAnnualSalaryForCalculation(owner, 1L, FinancialYear.FY_2025_26)).getStatusCode());
        TaxDocument rejected = document(owner); rejected.setExtraction("{}", "{}", "REVIEW_REQUIRED"); rejected.markRejected();
        DocumentService rejectedService = calculationService(owner, rejected, new ApprovedSalarySlip(rejected, owner, null, "2025-2026", BigDecimal.ONE, null, null));
        assertEquals(HttpStatus.CONFLICT, assertThrows(ResponseStatusException.class, () -> rejectedService.approvedAnnualSalaryForCalculation(owner, 1L, FinancialYear.FY_2025_26)).getStatusCode());
    }

    @Test
    void rejectsMissingSalaryOrWrongFinancialYearForCalculation() throws Exception {
        AppUser owner = user(); TaxDocument document = document(owner); document.markApproved();
        DocumentService missingSalary = calculationService(owner, document, new ApprovedSalarySlip(document, owner, null, "2025-2026", null, null, null));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () -> missingSalary.approvedAnnualSalaryForCalculation(owner, 1L, FinancialYear.FY_2025_26)).getStatusCode());
        DocumentService wrongYear = calculationService(owner, document, new ApprovedSalarySlip(document, owner, null, "2024-2025", BigDecimal.ONE, null, null));
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, () -> wrongYear.approvedAnnualSalaryForCalculation(owner, 1L, FinancialYear.FY_2025_26)).getStatusCode());
    }

    @Test
    void doesNotExposeAnotherUsersApprovedSalary() throws Exception {
        DocumentService service = calculationService(user(), document(user()), null);
        AppUser other = new AppUser("other@example.com", "hash", "Other");
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ResponseStatusException.class, () -> service.approvedAnnualSalaryForCalculation(other, 1L, FinancialYear.FY_2025_26)).getStatusCode());
    }

    private DocumentService service(DocumentRepository repository, long maximumBytes) throws Exception {
        return new DocumentService(repository, approvedRepository(), temporaryDirectory.toString(), new ObjectMapper(),
                "http://localhost:8000", maximumBytes, 100, 100);
    }

    private DocumentRepository savingRepository() {
        return repositoryReturning(null);
    }

    private DocumentRepository repositoryReturning(Optional<TaxDocument> foundDocument) {
        return (DocumentRepository) Proxy.newProxyInstance(
                DocumentRepository.class.getClassLoader(),
                new Class<?>[] {DocumentRepository.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("recoverStale") || method.getName().equals("heartbeat")) return 0;
                    if (method.getName().equals("failOcr")) { if (foundDocument != null && foundDocument.isPresent()) foundDocument.get().markFailed(); return 1; }
                    if (method.getName().equals("claimOcr")) {
                        if (foundDocument != null && foundDocument.isPresent()) { foundDocument.get().markProcessing(); return 1; }
                        return 0;
                    }
                    if (method.getName().equals("save")) {
                        return args[0];
                    }
                    if (method.getName().equals("findByIdAndUser")) {
                        return foundDocument == null ? Optional.empty() : foundDocument;
                    }
                    if (method.getName().equals("toString")) {
                        return "DocumentRepository test double";
                    }
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private AppUser user() {
        return new AppUser("user@example.com", "hash", "User");
    }

    private ApprovedSalarySlipRepository approvedRepository() {
        return (ApprovedSalarySlipRepository) Proxy.newProxyInstance(
                ApprovedSalarySlipRepository.class.getClassLoader(),
                new Class<?>[] {ApprovedSalarySlipRepository.class},
                (proxy, method, args) -> {
                    if (method.getName().equals("findByDocument")) return Optional.empty();
                    if (method.getName().equals("save")) return args[0];
                    throw new UnsupportedOperationException(method.getName());
                });
    }

    private TaxDocument document(AppUser owner) { return new TaxDocument(owner, "slip.pdf", "safe.pdf", "Salary Slip", "application/pdf", 8); }
    private DocumentService calculationService(AppUser owner, TaxDocument document, ApprovedSalarySlip approved) throws Exception {
        DocumentRepository documents = (DocumentRepository) Proxy.newProxyInstance(DocumentRepository.class.getClassLoader(), new Class<?>[] {DocumentRepository.class},
                (proxy, method, args) -> (method.getName().equals("findByIdAndUser") || method.getName().equals("lockByIdAndUser")) && args[1] == owner ? Optional.of(document) : Optional.empty());
        ApprovedSalarySlipRepository salaries = (ApprovedSalarySlipRepository) Proxy.newProxyInstance(ApprovedSalarySlipRepository.class.getClassLoader(), new Class<?>[] {ApprovedSalarySlipRepository.class},
                (proxy, method, args) -> method.getName().equals("findByDocument") ? Optional.ofNullable(approved) : null);
        return new DocumentService(documents, salaries, temporaryDirectory.toString(), new ObjectMapper(), "http://localhost:8000", 100, 100, 100);
    }
}
