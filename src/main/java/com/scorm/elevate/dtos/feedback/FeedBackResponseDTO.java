package com.scorm.elevate.dtos.feedback;

import java.time.Instant;
import java.util.UUID;

public record FeedBackResponseDTO(
		
		UUID id,
		String fullName,
		String email,
		String message,
		Instant createdAt,
		Instant updatedAt

) {}