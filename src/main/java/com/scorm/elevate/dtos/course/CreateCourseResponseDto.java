package com.scorm.elevate.dtos.course;

import com.scorm.elevate.dtos.module.CreateModuleResponseDto;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.CompletionRuleType;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.LanguageType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateCourseResponseDto(
		UUID id,
		String title,
		String description,
		String category,
		String difficulty,
		LanguageType language,
		Long estimatedDuration,
		String thumbnail,
		Long timeRequirement,
		String requiredLessons,
		Instant dueDate,
		CompletionRuleType completionRule,
		ContentVisibilityType visibility,

		/** Whether this course's material may be taken off the platform. */
		Boolean allowDownload,
		String uploadVideo,
		String uploadQuiz,
		BigDecimal price,
		UUID teacherId,
		String teacherName,
		List<CreateModuleResponseDto> modules,
		Instant createdAt,
		Instant updatedAt
) {}
