package com.scorm.elevate.jobs;

import com.scorm.elevate.entity.backgroundJob.BackgroundJob;
import com.scorm.elevate.enums.JobStatus;
import com.scorm.elevate.enums.JobType;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.forbiddenException.ForbiddenException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.backgroundJobRepository.BackgroundJobRepository;
import com.scorm.elevate.service.backgroundJobService.BackgroundJobService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The job row is the only thing the browser can see once the request has
 * returned, so its state transitions are what the whole progress feature rests
 * on.
 */
class BackgroundJobServiceTest {

	private List<BackgroundJob> stored;
	private BackgroundJobRepository repository;
	private BackgroundJobService service;

	private final UUID owner = UUID.randomUUID();

	@BeforeEach
	void setUp() {
		stored = new ArrayList<>();
		repository = mock(BackgroundJobRepository.class);

		when(repository.save(any(BackgroundJob.class))).thenAnswer(invocation -> {
			BackgroundJob job = invocation.getArgument(0);
			if (job.getId() == null) {
				job.setId(UUID.randomUUID());
			}
			if (job.getCreatedAt() == null) {
				job.setCreatedAt(Instant.now());
			}
			job.setUpdatedAt(Instant.now());
			stored.removeIf(existing -> existing.getId().equals(job.getId()));
			stored.add(job);
			return job;
		});

		when(repository.findById(any(UUID.class))).thenAnswer(invocation -> {
			UUID id = invocation.getArgument(0);
			return stored.stream().filter(job -> job.getId().equals(id)).findFirst();
		});

		service = new BackgroundJobService(repository);
	}

	private BackgroundJob queued() {
		return service.enqueue(JobType.SCORM_PACKAGE_CREATE, owner, "Fire Safety Basics", "{}");
	}

	@Test
	void aNewJobStartsQueuedAtZero() {
		BackgroundJob job = queued();

		assertThat(job.getStatus()).isEqualTo(JobStatus.QUEUED);
		assertThat(job.getProgress()).isZero();
		assertThat(job.getResourceLabel()).isEqualTo("Fire Safety Basics");
		assertThat(job.getOwnerId()).isEqualTo(owner);
	}

	@Test
	void claimingMarksTheJobRunningSoASecondWorkerSkipsIt() {
		BackgroundJob job = queued();
		when(repository.findNextClaimable()).thenReturn(Optional.of(job));

		BackgroundJob claimed = service.claimNext().orElseThrow();

		assertThat(claimed.getStatus()).isEqualTo(JobStatus.RUNNING);
		assertThat(claimed.getStartedAt()).isNotNull();
		assertThat(claimed.getAttempts()).isEqualTo(1);
	}

	@Test
	void progressNeverMovesBackwards() {
		BackgroundJob job = queued();
		when(repository.findNextClaimable()).thenReturn(Optional.of(job));
		service.claimNext();

		service.reportProgress(job.getId(), 65, "Reading the SCORM manifest");
		// A later stage reporting a lower number would read as the upload restarting.
		service.reportProgress(job.getId(), 20, "Something out of order");

		assertThat(job.getProgress()).isEqualTo(65);
	}

	@Test
	void aRunningJobNeverReportsOneHundredPercent() {
		BackgroundJob job = queued();
		when(repository.findNextClaimable()).thenReturn(Optional.of(job));
		service.claimNext();

		service.reportProgress(job.getId(), 100, "Nearly there");

		// 100% belongs to success alone; anything else is the stuck bar this replaced.
		assertThat(job.getProgress()).isEqualTo(99);
	}

	@Test
	void progressIsIgnoredOnceAJobHasFinished() {
		BackgroundJob job = queued();
		when(repository.findNextClaimable()).thenReturn(Optional.of(job));
		service.claimNext();
		service.succeed(job.getId(), UUID.randomUUID(), "{}");

		service.reportProgress(job.getId(), 10, "Late update from a stale thread");

		assertThat(job.getStatus()).isEqualTo(JobStatus.SUCCEEDED);
		assertThat(job.getProgress()).isEqualTo(100);
	}

	@Test
	void successRecordsWhatWasProduced() {
		BackgroundJob job = queued();
		UUID packageId = UUID.randomUUID();

		service.succeed(job.getId(), packageId, "{\"scormContentId\":\"" + packageId + "\"}");

		assertThat(job.getStatus()).isEqualTo(JobStatus.SUCCEEDED);
		assertThat(job.getResourceId()).isEqualTo(packageId);
		assertThat(job.getFinishedAt()).isNotNull();
		assertThat(job.getErrorMessage()).isNull();
	}

	@Test
	void failureKeepsTheReasonTheAuthorNeedsToAct() {
		BackgroundJob job = queued();

		service.fail(job.getId(), "Invalid SCORM package: no imsmanifest.xml");

		assertThat(job.getStatus()).isEqualTo(JobStatus.FAILED);
		assertThat(job.getErrorMessage()).isEqualTo("Invalid SCORM package: no imsmanifest.xml");
	}

	@Test
	void aQueuedJobCanBeCancelled() {
		BackgroundJob job = queued();

		var cancelled = service.cancel(job.getId(), owner, false);

		assertThat(cancelled.status()).isEqualTo(JobStatus.CANCELLED);
	}

	@Test
	void aRunningJobCannotBeCancelledMidway() {
		BackgroundJob job = queued();
		when(repository.findNextClaimable()).thenReturn(Optional.of(job));
		service.claimNext();

		// Stopping halfway could leave a partly written package behind.
		assertThatThrownBy(() -> service.cancel(job.getId(), owner, false))
				.isInstanceOf(BadRequestException.class)
				.hasMessageContaining("already started");
	}

	@Test
	void anotherUsersJobIsNotReadable() {
		BackgroundJob job = queued();

		// A job result names a package its owner created; it is not public.
		assertThatThrownBy(() -> service.get(job.getId(), UUID.randomUUID(), false))
				.isInstanceOf(ForbiddenException.class);
	}

	@Test
	void administratorsCanInspectAnyJobWhenSupportingAnAuthor() {
		BackgroundJob job = queued();

		assertThat(service.get(job.getId(), UUID.randomUUID(), true).id()).isEqualTo(job.getId());
	}

	@Test
	void anUnknownJobIsNotFound() {
		assertThatThrownBy(() -> service.get(UUID.randomUUID(), owner, false))
				.isInstanceOf(NotFoundException.class);
	}

	@Test
	void stalledJobsAreFailedRatherThanLeftSpinning() {
		BackgroundJob job = queued();
		job.setStatus(JobStatus.RUNNING);
		when(repository.findByStatusAndUpdatedAtBefore(any(), any())).thenReturn(List.of(job));

		int reaped = service.reapStalled();

		assertThat(reaped).isEqualTo(1);
		assertThat(job.getStatus()).isEqualTo(JobStatus.FAILED);
		assertThat(job.getErrorMessage()).contains("stopped responding");
	}

	@Test
	void jobsInterruptedByARestartGoBackOnTheQueue() {
		BackgroundJob job = queued();
		job.setStatus(JobStatus.RUNNING);
		job.setStartedAt(Instant.now());
		when(repository.findByStatus(JobStatus.RUNNING)).thenReturn(List.of(job));

		service.requeueInterrupted();

		// A redeploy mid-publish must not silently lose the author's work.
		assertThat(job.getStatus()).isEqualTo(JobStatus.QUEUED);
		assertThat(job.getStartedAt()).isNull();
	}
}
