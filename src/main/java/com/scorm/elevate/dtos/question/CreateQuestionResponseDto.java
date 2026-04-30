package com.scorm.elevate.dtos.question;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateQuestionResponseDto(
		UUID id,
		String questionText,
		List<String> answerOptions,
		String correctAnswer,
		Instant createdAt,
		Instant updatedAt
) {}