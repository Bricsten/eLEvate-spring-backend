package com.scorm.elevate.service.platformSettingService;
import com.scorm.elevate.config.platformSettings.SettingKeys;
import com.scorm.elevate.entity.platformSetting.PlatformSetting;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.repository.platformSettingRepository.PlatformSettingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformSettingService {

	private static final int MAX_KEY_LENGTH = 191;
	private static final int MAX_VALUE_LENGTH = 20_000;

	private final PlatformSettingRepository platformSettingRepository;

	/**
	 * Settings are read on nearly every request (password policy, maintenance
	 * mode, sign-in limits), so the whole set is cached and refreshed on write
	 * rather than hitting the database each time.
	 */
	private final AtomicReference<Map<String, String>> cache = new AtomicReference<>(null);

	@Transactional(readOnly = true)
	public Map<String, String> getAllSettings() {
		Map<String, String> cached = cache.get();
		if (cached != null) {
			return cached;
		}

		Map<String, String> settings = new LinkedHashMap<>();
		platformSettingRepository.findAll()
				.forEach(setting -> settings.put(setting.getSettingKey(), setting.getSettingValue()));

		cache.set(Map.copyOf(settings));
		return settings;
	}

	/**
	 * The subset safe to expose without authentication: branding and formatting
	 * the sign-in page needs before anyone has signed in. Everything else --
	 * security policy, allowlists, operational toggles -- stays behind auth.
	 */
	@Transactional(readOnly = true)
	public Map<String, String> getPublicSettings() {
		Map<String, String> all = getAllSettings();
		Map<String, String> visible = new LinkedHashMap<>();

		for (String key : PUBLIC_KEYS) {
			String value = all.get(key);
			if (value != null && !value.isBlank()) {
				visible.put(key, value);
			}
		}
		return visible;
	}

	private static final List<String> PUBLIC_KEYS = List.of(
			SettingKeys.PLATFORM_NAME,
			SettingKeys.ORG_NAME,
			SettingKeys.SUPPORT_EMAIL,
			SettingKeys.PRIMARY_BRAND_COLOR,
			SettingKeys.PRIMARY_FONT,
			SettingKeys.HEADING_FONT,
			SettingKeys.DATE_FORMAT,
			SettingKeys.TIMEZONE,
			SettingKeys.LANGUAGE,
			SettingKeys.ALLOW_SELF_REGISTRATION,
			SettingKeys.MIN_PASSWORD_LENGTH,
			SettingKeys.REQUIRE_UPPERCASE,
			SettingKeys.REQUIRE_NUMBERS,
			SettingKeys.REQUIRE_SPECIAL
	);

	// ── Typed accessors ──────────────────────────────────────────────
	// Every caller must supply a default: a setting that has never been saved
	// has no row, and behaviour must not depend on the settings screen having
	// been visited.

	public String getString(String key, String fallback) {
		String value = getAllSettings().get(key);
		return value == null || value.isBlank() ? fallback : value.trim();
	}

	public boolean getBoolean(String key, boolean fallback) {
		String value = getAllSettings().get(key);
		if (value == null || value.isBlank()) {
			return fallback;
		}
		return "true".equalsIgnoreCase(value.trim());
	}

	public int getInt(String key, int fallback) {
		String value = getAllSettings().get(key);
		if (value == null || value.isBlank()) {
			return fallback;
		}
		try {
			// Values arrive from number inputs but may carry stray text ("30 minutes").
			return Integer.parseInt(value.trim().split("\s+")[0]);
		} catch (NumberFormatException e) {
			log.warn("Setting '{}' is not a number ({}); using default {}", key, value, fallback);
			return fallback;
		}
	}

	/** Splits a comma or newline separated setting into trimmed, non-empty entries. */
	public List<String> getList(String key) {
		String value = getAllSettings().get(key);
		if (value == null || value.isBlank()) {
			return List.of();
		}
		return Arrays.stream(value.split("[,\n]"))
				.map(String::trim)
				.filter(entry -> !entry.isEmpty())
				.toList();
	}

	/**
	 * Writes the supplied settings, leaving any key not present in the map alone.
	 * Partial updates matter here: each settings tab saves only its own fields.
	 */
	@Transactional
	public Map<String, String> updateSettings(Map<String, String> incoming) {
		if (incoming == null || incoming.isEmpty()) {
			throw new BadRequestException("No settings were provided to save.");
		}

		String actor = currentActor();

		incoming.forEach((key, value) -> {
			if (key == null || key.isBlank()) {
				throw new BadRequestException("Setting keys cannot be blank.");
			}
			if (key.length() > MAX_KEY_LENGTH) {
				throw new BadRequestException("Setting key is too long: " + key);
			}
			if (value != null && value.length() > MAX_VALUE_LENGTH) {
				throw new BadRequestException("Value for '" + key + "' is too long to store.");
			}

			PlatformSetting setting = platformSettingRepository.findById(key)
					.orElseGet(() -> {
						PlatformSetting created = new PlatformSetting();
						created.setSettingKey(key);
						return created;
					});

			setting.setSettingValue(value);
			setting.setUpdatedAt(Instant.now());
			setting.setUpdatedBy(actor);
			platformSettingRepository.save(setting);
		});

		cache.set(null);
		log.info("{} updated {} platform setting(s)", actor, incoming.size());
		return getAllSettings();
	}

	private String currentActor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication == null ? "system" : authentication.getName();
	}
}
