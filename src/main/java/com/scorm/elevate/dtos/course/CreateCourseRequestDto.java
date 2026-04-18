package com.scorm.elevate.dtos.course;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.CompletionRuleType;
import com.scorm.elevate.enums.LanguageType;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.UUID;

public record CreateCourseRequestDto(
		
		@NotBlank(message = "Title is required")
		String title,
		
		@NotBlank(message = "Description is required")
		String description,
		
		@NotNull(message = "Category is required")
		CategoryType category,
		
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
		
		@NotNull(message = "Due date is required")
		@Future(message = "Due date must be in the future")
		Instant dueDate,
		
		@NotNull(message = "Completion rule is required")
		CompletionRuleType completionRule,
		
		@NotBlank(message = "Upload video is required")
		MultipartFile uploadVideo, // video, audio
		
		@NotBlank(message = "Upload quiz is required")
		MultipartFile uploadQuiz, // Document in PDF, EXCEL format
		
		@NotNull(message = "Teacher ID is required")
		UUID teacherId

) {}