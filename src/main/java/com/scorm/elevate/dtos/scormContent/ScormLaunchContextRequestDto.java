package com.scorm.elevate.dtos.scormContent;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record ScormLaunchContextRequestDto(
		@NotNull(message = "Learner id is required")
		UUID learnerId,

		String mode
) {}
