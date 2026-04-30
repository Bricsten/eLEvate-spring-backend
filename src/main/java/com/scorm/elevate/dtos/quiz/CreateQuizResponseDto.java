package com.scorm.elevate.dtos.quiz;

import java.time.Instant;
import java.util.UUID;

public record CreateQuizResponseDto(
		UUID id,
		String title,
		String description,
		Integer passingScore,
		Integer timeLimitMinutes,
		Instant createdAt,
		Instant updatedAt
) {}