package com.scorm.elevate.dtos.assignment;

import jakarta.validation.constraints.NotNull;

/**
 * Changes what a learner may do with something assigned to them.
 *
 * <p>{@code canDownload} is optional: null means "leave it as it is", so a call
 * that only revokes access cannot silently withdraw a download permission
 * somebody granted separately.
 */
public record UpdateAssignmentAccessRequestDto(
		@NotNull(message = "Access revoked flag is required")
		Boolean accessRevoked,

		Boolean canDownload
) {}
