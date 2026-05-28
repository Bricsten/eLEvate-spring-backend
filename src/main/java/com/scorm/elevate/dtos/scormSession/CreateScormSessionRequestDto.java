package com.scorm.elevate.dtos.scormSession;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateScormSessionRequestDto(
		@NotNull(message = "SCORM content id is required")
		UUID scormContentId,

		@NotNull(message = "Learner id is required")
		UUID learnerId,

		String mode
) {}
