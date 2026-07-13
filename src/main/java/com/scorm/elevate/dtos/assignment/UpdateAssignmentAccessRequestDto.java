package com.scorm.elevate.dtos.assignment;

import jakarta.validation.constraints.NotNull;

public record UpdateAssignmentAccessRequestDto(
		@NotNull(message = "Access revoked flag is required")
		Boolean accessRevoked
) {}
