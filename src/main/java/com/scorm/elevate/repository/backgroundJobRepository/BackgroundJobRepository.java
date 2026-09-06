package com.scorm.elevate.repository.backgroundJobRepository;

import com.scorm.elevate.entity.backgroundJob.BackgroundJob;
import com.scorm.elevate.enums.JobStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BackgroundJobRepository extends JpaRepository<BackgroundJob, UUID> {

	/**
	 * The oldest unclaimed job, locked for this transaction.
	 *
	 * <p>SKIP LOCKED is what makes the claim safe: a second worker stepping over a
	 * row another worker already holds sees the next one instead of blocking, so
	 * two application instances never run the same job twice.
	 */
	@Query(
			value = """
					SELECT * FROM background_jobs
					WHERE status = 'QUEUED'
					ORDER BY created_at
					LIMIT 1
					FOR UPDATE SKIP LOCKED
					""",
			nativeQuery = true
	)
	Optional<BackgroundJob> findNextClaimable();

	List<BackgroundJob> findByOwnerIdOrderByCreatedAtDesc(UUID ownerId);

	/** Jobs the tray still needs to show: anything unfinished, plus recent results. */
	@Query("""
			SELECT j FROM BackgroundJob j
			WHERE j.ownerId = :ownerId
			  AND (j.status IN (com.scorm.elevate.enums.JobStatus.QUEUED,
			                    com.scorm.elevate.enums.JobStatus.RUNNING)
			       OR j.updatedAt >= :since)
			ORDER BY j.createdAt DESC
			""")
	List<BackgroundJob> findActiveOrRecent(@Param("ownerId") UUID ownerId, @Param("since") Instant since);

	/** RUNNING jobs whose heartbeat has gone stale, i.e. the worker died. */
	List<BackgroundJob> findByStatusAndUpdatedAtBefore(JobStatus status, Instant before);

	List<BackgroundJob> findByStatus(JobStatus status);
}
