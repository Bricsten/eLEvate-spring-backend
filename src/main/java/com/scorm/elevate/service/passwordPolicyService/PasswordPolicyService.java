package com.scorm.elevate.service.passwordPolicyService;
import com.scorm.elevate.config.platformSettings.SettingKeys;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.service.platformSettingService.PlatformSettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Enforces the password rules configured on the settings screen.
 *
 * <p>Applied everywhere a password is set -- registration, reset, first-time
 * creation and change -- so the configured policy cannot be bypassed by using a
 * different entry point.
 */
@Service
@RequiredArgsConstructor
public class PasswordPolicyService {

	private static final int DEFAULT_MIN_LENGTH = 8;
	private static final int ABSOLUTE_MIN_LENGTH = 6;
	private static final int MAX_LENGTH = 200;

	private final PlatformSettingService platformSettingService;

	/** Throws with every unmet requirement listed, rather than one at a time. */
	public void validate(String password) {
		if (password == null || password.isBlank()) {
			throw new BadRequestException("Password is required.");
		}

		// A configured minimum below the floor would weaken every account, and one
		// above the field length would lock everyone out.
		int configuredMin = platformSettingService.getInt(SettingKeys.MIN_PASSWORD_LENGTH, DEFAULT_MIN_LENGTH);
		int minLength = Math.min(Math.max(configuredMin, ABSOLUTE_MIN_LENGTH), 64);

		List<String> problems = new ArrayList<>();

		if (password.length() < minLength) {
			problems.add("be at least " + minLength + " characters long");
		}
		if (password.length() > MAX_LENGTH) {
			problems.add("be no longer than " + MAX_LENGTH + " characters");
		}
		if (platformSettingService.getBoolean(SettingKeys.REQUIRE_UPPERCASE, false)
				&& password.chars().noneMatch(Character::isUpperCase)) {
			problems.add("contain an uppercase letter");
		}
		if (platformSettingService.getBoolean(SettingKeys.REQUIRE_NUMBERS, false)
				&& password.chars().noneMatch(Character::isDigit)) {
			problems.add("contain a number");
		}
		if (platformSettingService.getBoolean(SettingKeys.REQUIRE_SPECIAL, false)
				&& password.chars().allMatch(Character::isLetterOrDigit)) {
			problems.add("contain a special character");
		}

		if (!problems.isEmpty()) {
			throw new BadRequestException("Password must " + String.join(", ", problems) + ".");
		}
	}

	/** The active policy, so the sign-up form can state the rules up front. */
	public PasswordPolicy describe() {
		return new PasswordPolicy(
				Math.min(Math.max(
						platformSettingService.getInt(SettingKeys.MIN_PASSWORD_LENGTH, DEFAULT_MIN_LENGTH),
						ABSOLUTE_MIN_LENGTH), 64),
				platformSettingService.getBoolean(SettingKeys.REQUIRE_UPPERCASE, false),
				platformSettingService.getBoolean(SettingKeys.REQUIRE_NUMBERS, false),
				platformSettingService.getBoolean(SettingKeys.REQUIRE_SPECIAL, false)
		);
	}

	public record PasswordPolicy(
			int minLength,
			boolean requireUppercase,
			boolean requireNumbers,
			boolean requireSpecialCharacters
	) {}
}
