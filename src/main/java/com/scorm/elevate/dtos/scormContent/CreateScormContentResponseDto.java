package com.scorm.elevate.dtos.scormContent;

import com.scorm.elevate.enums.*;

import java.time.Instant;
import java.util.UUID;

public record CreateScormContentResponseDto(
		
		UUID id,
		String title,
		String description,
		Integer packageVersion,
		ScormVersionType scormVersion,
		CategoryType category,
		DifficultyType difficulty,
		Long estimatedDuration,
		Long packageSizeBytes,
		String tags,
		String uploadPackages,
		String sourceType,
		UUID draftId,
		String manifestIdentifier,
		String launchFile,
		Integer resourceCount,
		String authorName,
		String organization,
		LanguageType language,
		String keywords,
		String thumbnail,
		ContentVisibilityType visibility,
		ScormStatus status,
		Instant createdAt,
		Instant updatedAt

) { }
