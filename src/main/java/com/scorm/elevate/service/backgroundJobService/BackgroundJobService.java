package com.scorm.elevate.service.backgroundJobService;

import com.scorm.elevate.dtos.backgroundJob.BackgroundJobDto;
import com.scorm.elevate.entity.backgroundJob.BackgroundJob;
import com.scorm.elevate.enums.JobStatus;
import com.scorm.elevate.enums.JobType;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.forbiddenException.ForbiddenException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.backgroundJobRepository.BackgroundJobRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Owns the job rows: creation, claiming, progress and completion.
 *
 * <p>Every write here runs in its own transaction. That is the point: the worker
 * holds a long transaction while it uploads and parses, and progress written
 * inside it would not be visible to the polling browser until the whole thing
 * committed — which is exactly the information the author is waiting for.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BackgroundJobService {

	private final BackgroundJobRepository backgroundJobRepository;

	/** How far back the tray shows finished jobs. */
	private static final Duration RECENT_WINDOW = Duration.ofHours(12);

	/** A RUNNING job untouched for this long has lost its worker. */
	private static final Duration HEARTBEAT_TIMEOUT = Duration.ofMinutes(30);

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public BackgroundJob enqueue(JobType type, UUID ownerId, String resourceLabel, String payloadJson) {
		BackgroundJob job = BackgroundJob.builder()
				.jobType(type)
				.status(JobStatus.QUEUED)
				.progress(0)
				.stage("Queued")
				.ownerId(ownerId)
				.resourceLabel(resourceLabel)
				.payloadJson(payloadJson)
				.build();

		BackgroundJob saved = backgroundJobRepository.save(job);
		log.info("Queued {} job {} for owner {}", type, saved.getId(), ownerId);
		return saved;
	}

	/**
	 * Takes the oldest queued job and marks it RUNNING.
	 *
	 * <p>The row lock is held for the length of this transaction only, so the claim
	 * is atomic without holding a lock for the job's whole run.
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public Optional<BackgroundJob> claimNext() {
		return backgroundJobRepository.findNextClaimable().map(job -> {
			job.setStatus(JobStatus.RUNNING);
			job.setStartedAt(Instant.now());
			job.setAttempts(job.getAttempts() == null ? 1 : job.getAttempts() + 1);
			job.setStage("Starting");
			job.setProgress(Math.max(job.getProgress() == null ? 0 : job.getProgress(), 1));
			return backgroundJobRepository.save(job);
		});
	}

	/**
	 * Records progress. Percent never moves backwards: a later stage reporting a
	 * lower number would read to the author as the upload restarting.
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void reportProgress(UUID jobId, int percent, String stage) {
		backgroundJobRepository.findById(jobId).ifPresent(job -> {
			if (job.getStatus() != JobStatus.RUNNING) {
				return;
			}
			int clamped = Math.max(0, Math.min(99, percent));
			job.setProgress(Math.max(job.getProgress() == null ? 0 : job.getProgress(), clamped));
			job.setStage(stage);
			job.setUpdatedAt(Instant.now());
			backgroundJobRepository.save(job);
		});
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void succeed(UUID jobId, UUID resourceId, String resultJson) {
		backgroundJobRepository.findById(jobId).ifPresent(job -> {
			job.setStatus(JobStatus.SUCCEEDED);
			job.setProgress(100);
			job.setStage("Complete");
			job.setResourceId(resourceId);
			job.setResultJson(resultJson);
			job.setErrorMessage(null);
			job.setFinishedAt(Instant.now());
			backgroundJobRepository.save(job);
			log.info("Job {} succeeded, produced {}", jobId, resourceId);
		});
	}

	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void fail(UUID jobId, String message) {
		backgroundJobRepository.findById(jobId).ifPresent(job -> {
			job.setStatus(JobStatus.FAILED);
			job.setStage("Failed");
			job.setErrorMessage(message);
			job.setFinishedAt(Instant.now());
			backgroundJobRepository.save(job);
			log.warn("Job {} failed: {}", jobId, message);
		});
	}

	/**
	 * Cancels a job that has not started. A running job is left alone: stopping it
	 * midway could leave a half-written package behind.
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public BackgroundJobDto cancel(UUID jobId, UUID requesterId, boolean isStaff) {
		BackgroundJob job = requireVisible(jobId, requesterId, isStaff);

		if (job.getStatus() != JobStatus.QUEUED) {
			throw new BadRequestException(
					job.getStatus() == JobStatus.RUNNING
							? "This job has already started and cannot be cancelled."
							: "This job has already finished."
			);
		}

		job.setStatus(JobStatus.CANCELLED);
		job.setStage("Cancelled");
		job.setFinishedAt(Instant.now());
		return BackgroundJobDto.from(backgroundJobRepository.save(job));
	}

	@Transactional(readOnly = true)
	public BackgroundJobDto get(UUID jobId, UUID requesterId, boolean isStaff) {
		return BackgroundJobDto.from(requireVisible(jobId, requesterId, isStaff));
	}

	/** Everything the requester's tray should currently show. */
	@Transactional(readOnly = true)
	public List<BackgroundJobDto> listMine(UUID ownerId) {
		return backgroundJobRepository
				.findActiveOrRecent(ownerId, Instant.now().minus(RECENT_WINDOW))
				.stream()
				.map(BackgroundJobDto::from)
				.toList();
	}

	/**
	 * Fails jobs whose worker died, so the tray stops showing a spinner that will
	 * never move. Called by the queue worker on a schedule.
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public int reapStalled() {
		List<BackgroundJob> stalled = backgroundJobRepository.findByStatusAndUpdatedAtBefore(
				JobStatus.RUNNING, Instant.now().minus(HEARTBEAT_TIMEOUT)
		);

		stalled.forEach(job -> {
			job.setStatus(JobStatus.FAILED);
			job.setStage("Failed");
			job.setErrorMessage("The server stopped responding while this job was running. Please try again.");
			job.setFinishedAt(Instant.now());
		});

		if (!stalled.isEmpty()) {
			backgroundJobRepository.saveAll(stalled);
			log.warn("Reaped {} stalled job(s)", stalled.size());
		}
		return stalled.size();
	}

	/**
	 * On startup, returns jobs left RUNNING by a redeploy to the queue so they are
	 * picked up again rather than silently lost.
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public List<BackgroundJob> requeueInterrupted() {
		List<BackgroundJob> interrupted = backgroundJobRepository.findByStatus(JobStatus.RUNNING);

		interrupted.forEach(job -> {
			job.setStatus(JobStatus.QUEUED);
			job.setStage("Queued again after a server restart");
			job.setStartedAt(null);
		});

		if (!interrupted.isEmpty()) {
			backgroundJobRepository.saveAll(interrupted);
			log.warn("Requeued {} job(s) interrupted by a restart", interrupted.size());
		}
		return interrupted;
	}

	private BackgroundJob requireVisible(UUID jobId, UUID requesterId, boolean isStaff) {
		BackgroundJob job = backgroundJobRepository.findById(jobId)
				.orElseThrow(() -> new NotFoundException("No job found with id " + jobId));

		// A job's result names a package the owner created; it is not public.
		if (!isStaff && (job.getOwnerId() == null || !job.getOwnerId().equals(requesterId))) {
			throw new ForbiddenException("This job belongs to another user.");
		}
		return job;
	}
}
