package com.scorm.elevate.dtos.scormContent;

import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.DifficultyType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.enums.ScormStatus;

import java.time.Instant;
import java.util.UUID;

public record CreateScormContentResponseDto(
		
		UUID id,
		String title,
		String description,
		Integer packageVersion,
		String scormVersion,
		CategoryType category,
		DifficultyType difficulty,
		Long estimatedDuration,
		String tags,
		String uploadPackages,
		String authorName,
		String organization,
		LanguageType language,
		String keywords,
		String thumbnail,
		ScormStatus status,
		Instant createdAt,
		Instant updatedAt

) { }