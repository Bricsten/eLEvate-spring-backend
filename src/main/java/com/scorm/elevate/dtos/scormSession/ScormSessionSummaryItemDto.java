package com.scorm.elevate.dtos.scormSession;

import com.scorm.elevate.enums.ScormSessionStatus;

import java.time.Instant;
import java.util.UUID;

public record ScormSessionSummaryItemDto(
		UUID id,
		UUID learnerId,
		String mode,
		ScormSessionStatus status,
		Integer progress,
		Integer score,
		String completionStatus,
		String successStatus,
		Long durationSeconds,
		Integer attemptNumber,
		Instant startedAt,
		Instant lastAccessedAt,
		Instant completedAt
) {}
