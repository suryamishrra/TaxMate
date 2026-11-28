package taxmate_backend.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.web.server.ResponseStatusException;
import taxmate_backend.entity.AppUser;
import taxmate_backend.entity.TaxDocument;
import taxmate_backend.repository.ApprovedSalarySlipRepository;
import taxmate_backend.repository.DocumentRepository;

class DocumentDeletionServiceTests {
    @TempDir Path dir;
    @Test void failedFileCleanupCanBeRetried() throws Exception {
        AppUser user = new AppUser("synthetic@example.test", "hash", "Test");
        TaxDocument doc = new TaxDocument(user, "synthetic.pdf", "synthetic.pdf", "Salary Slip", "application/pdf", 8);
        // Use a nonempty directory to cause deletion to fail without changing real files.
        Path target = dir.resolve("synthetic.pdf");
        Files.createDirectory(target);
        Files.writeString(target.resolve("child"), "synthetic");
        var field = TaxDocument.class.getDeclaredField("extractionStatus"); field.setAccessible(true); field.set(doc, "DELETING");
        DocumentRepository docs = mock(DocumentRepository.class);
        ApprovedSalarySlipRepository salaries = mock(ApprovedSalarySlipRepository.class);
        when(docs.lockByIdAndUser(1L, user)).thenReturn(Optional.of(doc));
        when(salaries.findByDocument(doc)).thenReturn(Optional.empty());
        DocumentDeletionService service = new DocumentDeletionService(docs, salaries, dir.toString());
        assertThrows(ResponseStatusException.class, () -> service.cleanup(user, 1L));
        verify(docs, never()).delete(any());
        assertEquals("DELETING", doc.getExtractionStatus());
        Files.delete(target.resolve("child"));
        service.cleanup(user, 1L);
        assertFalse(Files.exists(target));
        verify(docs).delete(doc);
    }
}
