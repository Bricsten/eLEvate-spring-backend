package com.scorm.elevate.settings;

import com.scorm.elevate.config.platformSettings.SettingKeys;
import com.scorm.elevate.entity.platformSetting.PlatformSetting;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.repository.platformSettingRepository.PlatformSettingRepository;
import com.scorm.elevate.service.platformSettingService.PlatformSettingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Settings are read on nearly every request, so the accessors must be safe with
 * missing or malformed values and must not expose security policy publicly.
 */
class PlatformSettingServiceTest {

	private List<PlatformSetting> stored;
	private PlatformSettingRepository repository;
	private PlatformSettingService service;

	private static PlatformSetting setting(String key, String value) {
		PlatformSetting entity = new PlatformSetting();
		entity.setSettingKey(key);
		entity.setSettingValue(value);
		return entity;
	}

	@BeforeEach
	void setUp() {
		stored = new ArrayList<>();
		repository = mock(PlatformSettingRepository.class);
		when(repository.findAll()).thenAnswer(invocation -> stored);
		when(repository.findById(anyString())).thenAnswer(invocation -> {
			String key = invocation.getArgument(0, String.class);
			return stored.stream().filter(item -> item.getSettingKey().equals(key)).findFirst();
		});
		when(repository.save(any(PlatformSetting.class))).thenAnswer(invocation -> {
			PlatformSetting saved = invocation.getArgument(0);
			stored.removeIf(item -> item.getSettingKey().equals(saved.getSettingKey()));
			stored.add(saved);
			return saved;
		});
		service = new PlatformSettingService(repository);
	}

	@Test
	void fallsBackToTheSuppliedDefaultWhenNothingIsStored() {
		// Behaviour must not depend on anyone having opened the settings screen.
		assertThat(service.getString(SettingKeys.PLATFORM_NAME, "eLEvate")).isEqualTo("eLEvate");
		assertThat(service.getBoolean(SettingKeys.MAINTENANCE_MODE, false)).isFalse();
		assertThat(service.getInt(SettingKeys.MIN_PASSWORD_LENGTH, 8)).isEqualTo(8);
	}

	@Test
	void treatsBlankValuesAsUnset() {
		stored.add(setting(SettingKeys.PLATFORM_NAME, "   "));

		assertThat(service.getString(SettingKeys.PLATFORM_NAME, "eLEvate")).isEqualTo("eLEvate");
	}

	@Test
	void survivesANumericSettingThatIsNotANumber() {
		stored.add(setting(SettingKeys.LOCKOUT_DURATION, "thirty minutes"));

		assertThat(service.getInt(SettingKeys.LOCKOUT_DURATION, 30)).isEqualTo(30);
	}

	@Test
	void readsALeadingNumberFromAValueCarryingUnits() {
		stored.add(setting(SettingKeys.SESSION_TIMEOUT, "45 minutes"));

		assertThat(service.getInt(SettingKeys.SESSION_TIMEOUT, 60)).isEqualTo(45);
	}

	@Test
	void splitsListSettingsOnCommasAndNewlines() {
		stored.add(setting(SettingKeys.ALLOWED_IPS, "10.0.0.1, 10.0.0.2\n\n 10.0.0.3 ,"));

		assertThat(service.getList(SettingKeys.ALLOWED_IPS))
				.containsExactly("10.0.0.1", "10.0.0.2", "10.0.0.3");
	}

	@Test
	void cachesReadsAndRefreshesThemOnWrite() {
		stored.add(setting(SettingKeys.PLATFORM_NAME, "First"));

		service.getAllSettings();
		service.getAllSettings();
		verify(repository, times(1)).findAll();

		service.updateSettings(Map.of(SettingKeys.PLATFORM_NAME, "Second"));

		assertThat(service.getString(SettingKeys.PLATFORM_NAME, "")).isEqualTo("Second");
	}

	@Test
	void leavesKeysAbsentFromTheUpdateUntouched() {
		// Each settings tab saves only its own fields.
		stored.add(setting(SettingKeys.PLATFORM_NAME, "Keep me"));

		service.updateSettings(Map.of(SettingKeys.SUPPORT_EMAIL, "help@example.com"));

		assertThat(service.getString(SettingKeys.PLATFORM_NAME, "")).isEqualTo("Keep me");
		assertThat(service.getString(SettingKeys.SUPPORT_EMAIL, "")).isEqualTo("help@example.com");
	}

	@Test
	void rejectsAnEmptyUpdate() {
		assertThatThrownBy(() -> service.updateSettings(Map.of()))
				.isInstanceOf(BadRequestException.class);
	}

	@Test
	void publicSettingsExposeBrandingButNeverSecurityPolicy() {
		stored.add(setting(SettingKeys.PLATFORM_NAME, "Acme"));
		stored.add(setting(SettingKeys.ALLOWED_IPS, "10.0.0.1"));
		stored.add(setting(SettingKeys.MAINTENANCE_MODE, "true"));

		Map<String, String> visible = service.getPublicSettings();

		assertThat(visible).containsEntry(SettingKeys.PLATFORM_NAME, "Acme");
		// An allowlist or maintenance flag must not be readable before sign-in.
		assertThat(visible).doesNotContainKey(SettingKeys.ALLOWED_IPS);
		assertThat(visible).doesNotContainKey(SettingKeys.MAINTENANCE_MODE);
	}

	@Test
	void repositoryIsQueriedOnceEvenForManyAccessorCalls() {
		stored.add(setting(SettingKeys.MIN_PASSWORD_LENGTH, "10"));

		for (int i = 0; i < 25; i++) {
			service.getInt(SettingKeys.MIN_PASSWORD_LENGTH, 8);
		}

		verify(repository, times(1)).findAll();
	}
}
