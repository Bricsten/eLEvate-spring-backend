package com.scorm.elevate.dtos.quizAttempt;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record QuizAttemptRequestDto(
		@NotNull(message = "courseId is required") UUID courseId,
		@NotBlank(message = "moduleId is required") String moduleId,
		@NotNull(message = "score is required")
		@Min(value = 0, message = "score cannot be negative")
		@Max(value = 100, message = "score cannot exceed 100")
		Integer score
) {}
