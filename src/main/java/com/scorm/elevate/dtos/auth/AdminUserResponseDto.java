package com.scorm.elevate.dtos.auth;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.scorm.elevate.enums.UserRole;

import java.time.Instant;
import java.util.UUID;

/**
 * One account, whatever role it holds.
 *
 * <p>Users and Access listed students only, so the moment an administrator
 * promoted somebody the account vanished from the page -- they could not find
 * them, change them back, or block them.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AdminUserResponseDto(
		UUID id,
		String firstName,
		String lastName,
		String email,
		UserRole role,
		String roleLabel,
		boolean accountVerified,
		boolean accountActive,
		boolean accountBlocked,

		/** Invited but never accepted: no password set and the token still on file. */
		boolean invitationPending,

		/** Invited, never accepted, and the link has since expired. */
		boolean invitationExpired,

		Instant invitationExpiresAt,
		Instant createdAt,
		Instant updatedAt
) {}
