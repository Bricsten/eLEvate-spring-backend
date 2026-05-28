package com.scorm.elevate.dtos.scormContent;

import java.util.UUID;

public record ScormManifestResourceResponseDto(
		UUID id,
		String resourceIdentifier,
		String href,
		String resourceType,
		String scormType,
		String title,
		boolean launchable,
		Integer orderIndex
) {}
