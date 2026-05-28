package com.scorm.elevate.dtos.scormContent;

import java.time.Instant;
import java.util.UUID;

public record ScormPackageFileResponseDto(
		UUID id,
		UUID scormContentId,
		Integer versionNumber,
		String sourceType,
		String fileName,
		String contentType,
		Long fileSizeBytes,
		String fileUrl,
		Boolean originalArchive,
		Instant createdAt,
		Instant updatedAt
) {}
