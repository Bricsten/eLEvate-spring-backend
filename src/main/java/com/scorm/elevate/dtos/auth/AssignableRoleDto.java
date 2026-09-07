package com.scorm.elevate.dtos.auth;

import com.scorm.elevate.enums.UserRole;

/** A role that can actually be given to an account, and what it permits. */
public record AssignableRoleDto(
		UserRole role,
		String label,
		String description
) {
	public static AssignableRoleDto from(UserRole role) {
		return new AssignableRoleDto(role, label(role), role.describe());
	}

	/** Title case, so the UI does not have to render SUPER_ADMIN at a person. */
	private static String label(UserRole role) {
		String[] words = role.name().split("_");
		StringBuilder label = new StringBuilder();
		for (String word : words) {
			if (!label.isEmpty()) label.append(' ');
			label.append(word.charAt(0)).append(word.substring(1).toLowerCase());
		}
		return label.toString();
	}
}
