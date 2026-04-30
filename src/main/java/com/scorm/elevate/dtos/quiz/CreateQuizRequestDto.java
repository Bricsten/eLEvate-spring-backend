package com.scorm.elevate.dtos.quiz;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CreateQuizRequestDto(
		
		@NotBlank(message = "Quiz title is required")
		String title,
		
		@NotBlank(message = "Quiz description is required")
		String description,
		
		@NotNull(message = "Passing score is required")
		@Min(value = 0,   message = "Passing score cannot be less than 0")
		@Max(value = 100, message = "Passing score cannot exceed 100")
		Integer passingScore,
		
		@Min(value = 1, message = "Time limit must be at least 1 minute")
		Integer timeLimitMinutes
) {}

