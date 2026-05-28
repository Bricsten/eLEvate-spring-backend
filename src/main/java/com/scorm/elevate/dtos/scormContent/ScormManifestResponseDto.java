package com.scorm.elevate.dtos.scormContent;

import com.scorm.elevate.enums.ScormVersionType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ScormManifestResponseDto(
		UUID id,
		UUID scormContentId,
		String identifier,
		String title,
		String description,
		String launchFile,
		ScormVersionType scormVersion,
		Integer resourceCount,
		String rawManifestXml,
		List<ScormManifestResourceResponseDto> resources,
		Instant createdAt,
		Instant updatedAt
) {}
