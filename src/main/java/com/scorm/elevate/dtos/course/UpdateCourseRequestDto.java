package com.scorm.elevate.dtos.course;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.CompletionRuleType;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.LanguageType;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;

public record UpdateCourseRequestDto(
		
		String title,
		String description,
		String category,
		String difficulty,
		LanguageType language,
		Long estimatedDuration,
		String thumbnail,
		Long timeRequirement,
		String requiredLessons,
		BigDecimal price,
		
		Instant dueDate,
		
		CompletionRuleType completionRule,
		ContentVisibilityType visibility,

		/**
		 * Whether this course's material may be taken off the platform.
		 *
		 * <p>Null leaves it as it is, like every other field here.
		 */
		Boolean allowDownload,

		/** When present, fully replaces the course's modules (media, quizzes, questions). */
		java.util.List<com.scorm.elevate.dtos.module.CreateModuleRequestDto> modules,

		MultipartFile uploadVideo,
		MultipartFile uploadQuiz

) {}
