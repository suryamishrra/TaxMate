package taxmate_backend.repository;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import taxmate_backend.entity.AppUser;
import taxmate_backend.entity.TaxDocument;

@Transactional(readOnly = true)
public interface DocumentRepository extends JpaRepository<TaxDocument, Long> {
    List<TaxDocument> findByUserOrderByUploadedAtDesc(AppUser user);
    long countByUser(AppUser user);
    long countByUserAndExtractionStatus(AppUser user,String status);
    boolean existsByUserAndExtractionStatusIn(AppUser user,java.util.Collection<String> statuses);
    @Query("select new taxmate_backend.dashboard.DashboardDocument(d.id,d.originalName,d.type,d.contentType,d.size,d.uploadedAt,d.extractionStatus,d.extractionError,d.extractionCompletedAt,d.reviewedAt,d.approvedAt,d.rejectedAt) from TaxDocument d where d.user = :user order by d.uploadedAt desc, d.id desc")
    List<taxmate_backend.dashboard.DashboardDocument> recentMetadata(@Param("user") AppUser user,org.springframework.data.domain.Pageable page);
    Optional<TaxDocument> findByIdAndUser(Long id, AppUser user);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from TaxDocument d where d.id = :id and d.user = :user")
    Optional<TaxDocument> lockByIdAndUser(@Param("id") Long id, @Param("user") AppUser user);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update TaxDocument d set d.extractionStatus = 'PROCESSING', d.extractionStartedAt = :started, d.extractionHeartbeatAt = :started, d.extractionAttemptId = :attempt, d.extractionError = null where d.id = :id and d.user = :user and d.extractionStatus not in ('PROCESSING', 'DELETING', 'APPROVED')")
    int claimOcr(@Param("id") Long id, @Param("user") AppUser user, @Param("started") java.time.Instant started, @Param("attempt") String attempt);

    @Modifying @Transactional
    @Query("update TaxDocument d set d.extractionHeartbeatAt = :now where d.id = :id and d.extractionStatus = 'PROCESSING' and d.extractionAttemptId = :attempt")
    int heartbeat(@Param("id") Long id, @Param("attempt") String attempt, @Param("now") java.time.Instant now);

    @Modifying @Transactional
    @Query("update TaxDocument d set d.extractionStatus = 'FAILED', d.extractionError = 'Processing was interrupted. Please retry.', d.extractionCompletedAt = :now, d.extractionAttemptId = null where d.user = :user and d.extractionStatus = 'PROCESSING' and (d.extractionHeartbeatAt < :cutoff or (d.extractionHeartbeatAt is null and (d.extractionStartedAt is null or d.extractionStartedAt < :cutoff)))")
    int recoverStale(@Param("user") AppUser user, @Param("cutoff") java.time.Instant cutoff, @Param("now") java.time.Instant now);

    @Modifying @Transactional
    @Query("update TaxDocument d set d.extractionStatus = 'FAILED', d.extractionError = :message, d.extractionCompletedAt = :now, d.extractionAttemptId = null where d.id = :id and d.user = :user and d.extractionStatus = 'PROCESSING' and d.extractionAttemptId = :attempt")
    int failOcr(@Param("id") Long id, @Param("user") AppUser user, @Param("attempt") String attempt, @Param("message") String message, @Param("now") java.time.Instant now);

    @Modifying @Transactional
    @Query("update TaxDocument d set d.extractionStatus = 'REVIEW_REQUIRED', d.extractionJson = :normalized, d.originalOcrJson = :raw, d.extractionCompletedAt = :now, d.extractionAttemptId = null, d.extractionError = null where d.id = :id and d.user = :user and d.extractionStatus = 'PROCESSING' and d.extractionAttemptId = :attempt")
    int finishOcr(@Param("id") Long id, @Param("user") AppUser user, @Param("attempt") String attempt, @Param("normalized") String normalized, @Param("raw") String raw, @Param("now") java.time.Instant now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Transactional
    @Query("update TaxDocument d set d.extractionStatus = 'DELETING' where d.id = :id and d.user = :user and d.extractionStatus not in ('PROCESSING', 'DELETING')")
    int claimDeletion(@Param("id") Long id, @Param("user") AppUser user);
}
