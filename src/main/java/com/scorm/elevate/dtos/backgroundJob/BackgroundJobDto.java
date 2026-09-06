package com.scorm.elevate.dtos.backgroundJob;

import com.scorm.elevate.entity.backgroundJob.BackgroundJob;
import com.scorm.elevate.enums.JobStatus;
import com.scorm.elevate.enums.JobType;

import java.time.Instant;
import java.util.UUID;

/**
 * What the browser polls for. Deliberately excludes the payload, which holds
 * server-side staging paths.
 */
public record BackgroundJobDto(
		UUID id,
		JobType jobType,
		JobStatus status,
		int progress,
		String stage,
		UUID resourceId,
		String resourceLabel,
		String resultJson,
		String errorMessage,
		Instant createdAt,
		Instant startedAt,
		Instant finishedAt,
		Instant updatedAt
) {
	public static BackgroundJobDto from(BackgroundJob job) {
		return new BackgroundJobDto(
				job.getId(),
				job.getJobType(),
				job.getStatus(),
				job.getProgress() == null ? 0 : job.getProgress(),
				job.getStage(),
				job.getResourceId(),
				job.getResourceLabel(),
				job.getResultJson(),
				job.getErrorMessage(),
				job.getCreatedAt(),
				job.getStartedAt(),
				job.getFinishedAt(),
				job.getUpdatedAt()
		);
	}
}
