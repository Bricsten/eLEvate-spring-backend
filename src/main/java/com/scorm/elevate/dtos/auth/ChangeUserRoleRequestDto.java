package com.scorm.elevate.dtos.auth;

import com.scorm.elevate.enums.UserRole;
import jakarta.validation.constraints.NotNull;

/**
 * Moves an account to a different role.
 *
 * <p>There was no way to do this at all: an account created as a student stayed
 * a student, so promoting someone to teacher meant deleting them and inviting
 * them again under a new address.
 */
public record ChangeUserRoleRequestDto(
		@NotNull(message = "A role is required") UserRole role
) {}
