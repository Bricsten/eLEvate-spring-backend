package com.scorm.elevate.dtos.course;
import com.scorm.elevate.dtos.module.CreateModuleRequestDto;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.CompletionRuleType;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.LanguageType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateCourseRequestDto(
		
		@NotBlank(message = "Title is required")
		String title,
		
		@NotBlank(message = "Description is required")
		String description,
		
		@NotNull(message = "Category is required")
		String category,

		@NotBlank(message = "Difficulty is required")
		String difficulty,
		
		@NotNull(message = "Language is required")
		LanguageType language,
		
		@NotNull(message = "Estimated duration is required")
		Long estimatedDuration,
		
		@NotBlank(message = "Thumbnail is required")
		String thumbnail,
		
		@NotNull(message = "Time requirement is required")
		Long timeRequirement,
		
		@NotBlank(message = "Required lessons is required")
		String requiredLessons,
		
		@Future(message = "Due date must be in the future")
		Instant dueDate,
		
		@NotNull(message = "Completion rule is required")
		CompletionRuleType completionRule,

		ContentVisibilityType visibility,

		/**
		 * Whether this course's material may be taken off the platform.
		 *
		 * <p>Null means leave it as it is, which for a new course is off.
		 */
		Boolean allowDownload,
		
		@NotNull(message = "Price must be provided")
		BigDecimal price,
		
		@NotNull(message = "Teacher ID is required")
		UUID teacherId,
		
		// ✅ Nested modules with their quizzes and questions
		@Valid
		@NotEmpty(message = "A course must have at least one module")
		List<CreateModuleRequestDto> modules
) {}
