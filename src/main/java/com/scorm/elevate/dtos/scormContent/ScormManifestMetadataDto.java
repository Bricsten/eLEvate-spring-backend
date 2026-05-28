package com.scorm.elevate.dtos.scormContent;

import com.scorm.elevate.enums.ScormVersionType;

import java.util.List;

public record ScormManifestMetadataDto(
		String identifier,
		String title,
		String description,
		String launchFile,
		ScormVersionType scormVersion,
		int resourceCount,
		String rawManifestXml,
		List<ScormManifestResourceDto> resources
) {}
