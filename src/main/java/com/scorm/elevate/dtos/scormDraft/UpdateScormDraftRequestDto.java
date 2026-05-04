package com.scorm.elevate.dtos.scormDraft;

import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.DifficultyType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.enums.ScormVersionType;

public record UpdateScormDraftRequestDto(
		String title,
		String description,
		Integer packageVersion,
		ScormVersionType scormVersion,
		CategoryType category,
		DifficultyType difficulty,
		Long estimatedDuration,
		String tags,
		String authorName,
		String organization,
		LanguageType language,
		String keywords,
		String thumbnail,
		Integer passingScore,
		Integer maxAttempts,
		String completionRule,
		Boolean allowReview,
		Boolean trackTime,
		String status,
		String sourceType,
		String launchFile
) {}
