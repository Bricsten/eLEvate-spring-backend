package com.scorm.elevate.dtos.question;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateQuestionRequestDto(
		
		@NotBlank(message = "Question text is required")
		String questionText,
		
		@NotEmpty(message = "Answer options are required")
		@Size(min = 2, max = 6, message = "A question must have between 2 and 6 answer options")
		List<String> answerOptions,
		
		@NotBlank(message = "Correct answer is required")
		String correctAnswer
) {}