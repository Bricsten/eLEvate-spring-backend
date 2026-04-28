package com.scorm.elevate.dtos.course;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.CompletionRuleType;
import com.scorm.elevate.enums.LanguageType;
import jakarta.validation.constraints.Future;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;

public record UpdateCourseRequestDto(
		
		String title,
		String description,
		CategoryType category,
		LanguageType language,
		Long estimatedDuration,
		String thumbnail,
		Long timeRequirement,
		String requiredLessons,
		BigDecimal price,
		
		@Future(message = "Due date must be in the future")
		Instant dueDate,
		
		CompletionRuleType completionRule,
		MultipartFile uploadVideo,
		MultipartFile uploadQuiz

) {}