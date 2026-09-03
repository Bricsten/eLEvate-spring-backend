package com.scorm.elevate.dtos.platformSetting;
import jakarta.validation.constraints.NotNull;
import java.util.Map;

/** A batch of settings to write. Keys absent from the map are left untouched. */
public record PlatformSettingsUpdateRequestDto(
        @NotNull(message = "settings must be provided")
        Map<String, String> settings
) {}
