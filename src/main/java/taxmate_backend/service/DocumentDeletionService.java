package taxmate_backend.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import taxmate_backend.entity.AppUser;
import taxmate_backend.entity.TaxDocument;
import taxmate_backend.repository.ApprovedSalarySlipRepository;
import taxmate_backend.repository.DocumentRepository;

/** Completes a previously claimed deletion. A failed cleanup remains retryable. */
@Service
public class DocumentDeletionService {
    private final DocumentRepository documents;
    private final ApprovedSalarySlipRepository salaries;
    private final Path storage;

    public DocumentDeletionService(DocumentRepository documents, ApprovedSalarySlipRepository salaries,
            @Value("${taxmate.storage.path}") String storage) {
        this.documents = documents;
        this.salaries = salaries;
        this.storage = Path.of(storage).toAbsolutePath().normalize();
    }

    @Transactional
    public void cleanup(AppUser user, Long id) {
        TaxDocument document = documents.lockByIdAndUser(id, user)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Document not found"));
        if (!"DELETING".equals(document.getExtractionStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Document is not pending deletion");
        }
        Path file = storage.resolve(document.getStoredName()).normalize();
        if (!file.startsWith(storage) || file.equals(storage)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Document cleanup failed; retry later");
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException | SecurityException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Document cleanup failed; retry later");
        }
        salaries.findByDocument(document).ifPresent(salaries::delete);
        salaries.flush();
        documents.delete(document);
        documents.flush();
    }
}
