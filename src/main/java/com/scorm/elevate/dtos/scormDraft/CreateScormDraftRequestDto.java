package com.scorm.elevate.dtos.scormDraft;

import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.DifficultyType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.enums.ScormVersionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateScormDraftRequestDto(
		@NotBlank(message = "Title is required")
		String title,
		@NotBlank(message = "Description is required")
		String description,
		@NotNull(message = "Package version is required")
		Integer packageVersion,
		@NotNull(message = "SCORM version is required")
		ScormVersionType scormVersion,
		@NotNull(message = "Category is required")
		CategoryType category,
		@NotNull(message = "Difficulty is required")
		DifficultyType difficulty,
		@NotNull(message = "Estimated duration is required")
		Long estimatedDuration,
		String tags,
		String authorName,
		String organization,
		@NotNull(message = "Language is required")
		LanguageType language,
		String keywords,
		String thumbnail,
		Integer passingScore,
		Integer maxAttempts,
		String completionRule,
		Boolean allowReview,
		Boolean trackTime
) {}
