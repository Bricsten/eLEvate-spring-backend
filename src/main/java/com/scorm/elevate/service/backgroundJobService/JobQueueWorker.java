package com.scorm.elevate.service.backgroundJobService;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.scorm.elevate.dtos.backgroundJob.ScormJobPayload;
import com.scorm.elevate.entity.backgroundJob.BackgroundJob;
import com.scorm.elevate.service.jobStagingService.JobStagingService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Drains the job queue.
 *
 * <p>Claims are taken one at a time from the database rather than handed
 * straight to an executor, which is what makes the queue durable: a job that is
 * accepted but not yet started survives a redeploy, and two instances polling the
 * same table never run the same row twice.
 */
@Slf4j
@Component
public class JobQueueWorker {

	private final BackgroundJobService backgroundJobService;
	private final ScormJobRunner scormJobRunner;
	private final BulkInviteJobRunner bulkInviteJobRunner;
	private final JobStagingService jobStagingService;
	private final ObjectMapper objectMapper;
	private final Executor executor;
	private final int maxConcurrent;

	/** How many jobs this instance is running right now. */
	private final AtomicInteger inFlight = new AtomicInteger();

	public JobQueueWorker(
			BackgroundJobService backgroundJobService,
			ScormJobRunner scormJobRunner,
			BulkInviteJobRunner bulkInviteJobRunner,
			JobStagingService jobStagingService,
			ObjectMapper objectMapper,
			@Qualifier("backgroundJobExecutor") Executor executor,
			@Value("${jobs.max-concurrent:2}") int maxConcurrent
	) {
		this.backgroundJobService = backgroundJobService;
		this.scormJobRunner = scormJobRunner;
		this.bulkInviteJobRunner = bulkInviteJobRunner;
		this.jobStagingService = jobStagingService;
		this.objectMapper = objectMapper;
		this.executor = executor;
		this.maxConcurrent = Math.max(1, maxConcurrent);
	}

	/**
	 * A job left RUNNING when the process stopped had no chance to finish. Put it
	 * back on the queue so a redeploy mid-upload does not silently lose an author's
	 * work; the runner fails it cleanly if its staged file is gone.
	 */
	@PostConstruct
	void recoverInterruptedJobs() {
		try {
			backgroundJobService.requeueInterrupted();
		} catch (Exception e) {
			log.error("Could not requeue interrupted jobs on startup: {}", e.getMessage(), e);
		}
	}

	@Scheduled(fixedDelayString = "${jobs.poll-interval-ms:2000}")
	public void drain() {
		while (inFlight.get() < maxConcurrent) {
			Optional<BackgroundJob> claimed;
			try {
				claimed = backgroundJobService.claimNext();
			} catch (Exception e) {
				log.error("Could not claim the next job: {}", e.getMessage(), e);
				return;
			}

			if (claimed.isEmpty()) {
				return;
			}

			BackgroundJob job = claimed.get();
			inFlight.incrementAndGet();
			try {
				executor.execute(() -> {
					try {
						execute(job);
					} finally {
						inFlight.decrementAndGet();
					}
				});
			} catch (RuntimeException rejected) {
				// The pool refused the task, so nothing will ever run this job.
				// Fail it now rather than leaving it RUNNING until the reaper.
				inFlight.decrementAndGet();
				backgroundJobService.fail(job.getId(), "The server is too busy to process this right now. Please try again.");
				discardStaging(job);
				return;
			}
		}
	}

	/** Fails jobs whose worker died without updating them. */
	@Scheduled(fixedDelayString = "${jobs.reap-interval-ms:300000}")
	public void reap() {
		try {
			backgroundJobService.reapStalled();
			jobStagingService.sweepOrphans();
		} catch (Exception e) {
			log.error("Job reaper failed: {}", e.getMessage(), e);
		}
	}

	private void execute(BackgroundJob job) {
		if (!job.getJobType().usesStagedFiles()) {
			executeWithoutStaging(job);
			return;
		}

		if (!stagedFilesPresent(job)) {
			backgroundJobService.fail(
					job.getId(),
					"The uploaded file is no longer on the server, most likely because it restarted "
							+ "before this job ran. Please upload the package again."
			);
			discardStaging(job);
			return;
		}

		try {
			UUID resourceId = scormJobRunner.run(job);
			backgroundJobService.succeed(
					job.getId(), resourceId, objectMapper.writeValueAsString(new JobResult(resourceId))
			);
		} catch (Exception e) {
			log.error("Job {} failed", job.getId(), e);
			backgroundJobService.fail(job.getId(), describe(e));
		} finally {
			// The staged upload has served its purpose either way; a failed job is
			// retried by uploading again, not by reusing bytes of unknown state.
			discardStaging(job);
		}
	}

	/** Jobs that carry their own payload: nothing staged to check or clean up. */
	private void executeWithoutStaging(BackgroundJob job) {
		try {
			String resultJson = switch (job.getJobType()) {
				case BULK_INVITE -> bulkInviteJobRunner.run(
						job,
						(percent, stage) -> backgroundJobService.reportProgress(job.getId(), percent, stage)
				);
				default -> throw new IllegalStateException("No runner for job type " + job.getJobType());
			};

			backgroundJobService.succeed(job.getId(), null, resultJson);
		} catch (Exception e) {
			log.error("Job {} failed", job.getId(), e);
			backgroundJobService.fail(job.getId(), describe(e));
		}
	}

	private void discardStaging(BackgroundJob job) {
		readPayload(job).ifPresent(payload -> jobStagingService.discardContaining(payload.packagePath()));
	}

	private boolean stagedFilesPresent(BackgroundJob job) {
		return readPayload(job).map(payload -> jobStagingService.exists(payload.packagePath())).orElse(false);
	}

	private Optional<ScormJobPayload> readPayload(BackgroundJob job) {
		try {
			return Optional.of(objectMapper.readValue(job.getPayloadJson(), ScormJobPayload.class));
		} catch (Exception e) {
			log.error("Job {} has an unreadable payload: {}", job.getId(), e.getMessage());
			return Optional.empty();
		}
	}

	/**
	 * The message the author sees. A raw stack-trace message is worse than useless
	 * on a progress tray, so fall back to something actionable.
	 */
	private String describe(Exception e) {
		String message = e.getMessage();
		if (message == null || message.isBlank()) {
			return "The package could not be processed. Please try again, or contact support if it keeps failing.";
		}
		return message.length() > 1000 ? message.substring(0, 1000) : message;
	}

	/** The success payload the browser reads to navigate to the finished package. */
	private record JobResult(UUID scormContentId) {}
}
