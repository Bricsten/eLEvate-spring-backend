package com.scorm.elevate.dtos.scormSession;

import com.scorm.elevate.enums.ScormSessionStatus;

import java.time.Instant;
import java.util.UUID;

public record ScormSessionResponseDto(
		UUID id,
		UUID scormContentId,
		UUID learnerId,
		String mode,
		ScormSessionStatus status,
		Integer progress,
		Integer score,
		String location,
		String suspendData,
		String successStatus,
		String completionStatus,
		Long durationSeconds,
		Integer attemptNumber,
		String packageTitle,
		Integer packageVersion,
		String scormVersion,
		String manifestIdentifier,
		String launchFile,
		Integer resourceCount,
		String launchUrl,
		Instant startedAt,
		Instant lastAccessedAt,
		Instant completedAt,
		Instant createdAt,
		Instant updatedAt
) {}
