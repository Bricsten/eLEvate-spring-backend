package com.scorm.elevate.dtos.scormContent;

public record ScormManifestResourceDto(
		String identifier,
		String href,
		String title,
		String resourceType,
		String scormType
) {}
