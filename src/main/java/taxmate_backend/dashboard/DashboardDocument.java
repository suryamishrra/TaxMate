package taxmate_backend.dashboard;
import java.time.Instant;
/** Minimal document metadata used by the dashboard; no OCR text or salary fields. */
public record DashboardDocument(Long id,String originalName,String type,String contentType,long size,Instant uploadedAt,String extractionStatus,String extractionError,Instant extractionCompletedAt,Instant reviewedAt,Instant approvedAt,Instant rejectedAt) {}
