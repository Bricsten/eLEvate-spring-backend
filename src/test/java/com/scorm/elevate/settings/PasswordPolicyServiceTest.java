package com.scorm.elevate.settings;

import com.scorm.elevate.config.platformSettings.SettingKeys;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.service.passwordPolicyService.PasswordPolicyService;
import com.scorm.elevate.service.platformSettingService.PlatformSettingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The configured password rules must actually reject passwords that break them,
 * and must stay safe when the settings are missing or nonsensical.
 */
class PasswordPolicyServiceTest {

	private Map<String, String> settings;
	private PasswordPolicyService policy;

	@BeforeEach
	void setUp() {
		settings = new HashMap<>();
		PlatformSettingService settingService = mock(PlatformSettingService.class);

		when(settingService.getInt(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyInt()))
				.thenAnswer(invocation -> {
					String value = settings.get(invocation.getArgument(0, String.class));
					return value == null ? invocation.getArgument(1, Integer.class) : Integer.parseInt(value);
				});
		when(settingService.getBoolean(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyBoolean()))
				.thenAnswer(invocation -> {
					String value = settings.get(invocation.getArgument(0, String.class));
					return value == null ? invocation.getArgument(1, Boolean.class) : Boolean.parseBoolean(value);
				});

		policy = new PasswordPolicyService(settingService);
	}

	@Test
	void acceptsAPasswordMeetingTheDefaultPolicy() {
		assertThatCode(() -> policy.validate("correct-horse")).doesNotThrowAnyException();
	}

	@Test
	void rejectsAPasswordShorterThanTheConfiguredMinimum() {
		settings.put(SettingKeys.MIN_PASSWORD_LENGTH, "12");

		assertThatThrownBy(() -> policy.validate("short1A!"))
				.isInstanceOf(BadRequestException.class)
				.hasMessageContaining("at least 12 characters");
	}

	@Test
	void enforcesCharacterClassesOnlyWhenTheyAreTurnedOn() {
		assertThatCode(() -> policy.validate("alllowercase")).doesNotThrowAnyException();

		settings.put(SettingKeys.REQUIRE_UPPERCASE, "true");
		settings.put(SettingKeys.REQUIRE_NUMBERS, "true");
		settings.put(SettingKeys.REQUIRE_SPECIAL, "true");

		assertThatThrownBy(() -> policy.validate("alllowercase"))
				.isInstanceOf(BadRequestException.class);
		assertThatCode(() -> policy.validate("AllLower1!")).doesNotThrowAnyException();
	}

	@Test
	void reportsEveryUnmetRequirementAtOnce() {
		settings.put(SettingKeys.REQUIRE_UPPERCASE, "true");
		settings.put(SettingKeys.REQUIRE_NUMBERS, "true");
		settings.put(SettingKeys.REQUIRE_SPECIAL, "true");

		// Telling the user one rule at a time turns setting a password into guesswork.
		assertThatThrownBy(() -> policy.validate("lowercaseonly"))
				.hasMessageContaining("uppercase")
				.hasMessageContaining("number")
				.hasMessageContaining("special");
	}

	@Test
	void refusesToApplyAMinimumBelowTheSafetyFloor() {
		// A misconfigured minimum must not weaken every account on the platform.
		settings.put(SettingKeys.MIN_PASSWORD_LENGTH, "1");

		assertThatThrownBy(() -> policy.validate("ab"))
				.isInstanceOf(BadRequestException.class)
				.hasMessageContaining("at least 6 characters");
	}

	@Test
	void clampsAnAbsurdMinimumSoNobodyIsLockedOut() {
		settings.put(SettingKeys.MIN_PASSWORD_LENGTH, "5000");

		assertThat(policy.describe().minLength()).isEqualTo(64);
	}

	@Test
	void rejectsAnEmptyPassword() {
		assertThatThrownBy(() -> policy.validate("   "))
				.isInstanceOf(BadRequestException.class);
		assertThatThrownBy(() -> policy.validate(null))
				.isInstanceOf(BadRequestException.class);
	}

	@Test
	void describesTheActivePolicySoTheFormCanStateTheRules() {
		settings.put(SettingKeys.MIN_PASSWORD_LENGTH, "10");
		settings.put(SettingKeys.REQUIRE_NUMBERS, "true");

		PasswordPolicyService.PasswordPolicy described = policy.describe();

		assertThat(described.minLength()).isEqualTo(10);
		assertThat(described.requireNumbers()).isTrue();
		assertThat(described.requireUppercase()).isFalse();
	}
}
