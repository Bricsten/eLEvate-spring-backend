package com.scorm.elevate.dtos.scormContent;

import com.scorm.elevate.enums.ScormVersionType;

import java.util.List;

public record ScormZipValidationResponseDto(
		boolean valid,
		String manifestIdentifier,
		String manifestTitle,
		String launchFile,
		ScormVersionType detectedVersion,
		Integer resourceCount,
		List<String> warnings,
		List<String> errors
) {}
