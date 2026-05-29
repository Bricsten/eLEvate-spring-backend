package com.scorm.elevate.dtos.scormContent;

import com.scorm.elevate.enums.ScormStatus;
import com.scorm.elevate.enums.ScormVersionType;

import java.time.Instant;
import java.util.UUID;

public record ScormPackageVersionResponseDto(
		UUID id,
		UUID scormContentId,
		Integer versionNumber,
		String sourceType,
		String packageUrl,
		String thumbnailUrl,
		String manifestIdentifier,
		String launchFile,
		ScormVersionType scormVersion,
		ScormStatus status,
		String notes,
		Instant createdAt,
		Instant updatedAt
) {}
