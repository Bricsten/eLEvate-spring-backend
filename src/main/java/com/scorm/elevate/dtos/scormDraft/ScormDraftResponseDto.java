package com.scorm.elevate.dtos.scormDraft;

import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.DifficultyType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.enums.ScormStatus;
import com.scorm.elevate.enums.ScormVersionType;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ScormDraftResponseDto(
		UUID id,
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
		ScormStatus status,
		String sourceType,
		Integer passingScore,
		Integer maxAttempts,
		String completionRule,
		Boolean allowReview,
		Boolean trackTime,
		String launchFile,
		int lessonCount,
		int quizCount,
		int assetCount,
		List<ScormDraftLessonRequestDto> lessons,
		List<ScormDraftQuizRequestDto> quizzes,
		List<ScormDraftAssetRequestDto> assets,
		Instant createdAt,
		Instant updatedAt
) {}
