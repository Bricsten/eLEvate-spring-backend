package com.scorm.elevate.service.platformSettingService;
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
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class PlatformSettingService {

	private static final int MAX_KEY_LENGTH = 191;
	private static final int MAX_VALUE_LENGTH = 20_000;

	private final PlatformSettingRepository platformSettingRepository;

	@Transactional(readOnly = true)
	public Map<String, String> getAllSettings() {
		Map<String, String> settings = new LinkedHashMap<>();
		platformSettingRepository.findAll()
				.forEach(setting -> settings.put(setting.getSettingKey(), setting.getSettingValue()));
		return settings;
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

		log.info("{} updated {} platform setting(s)", actor, incoming.size());
		return getAllSettings();
	}

	private String currentActor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication == null ? "system" : authentication.getName();
	}
}
