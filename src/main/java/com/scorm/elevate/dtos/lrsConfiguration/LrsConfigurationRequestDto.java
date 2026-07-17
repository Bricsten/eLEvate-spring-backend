package com.scorm.elevate.dtos.lrsConfiguration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record LrsConfigurationRequestDto(
        @NotBlank(message = "LRS endpoint URL is required")
        @Pattern(regexp = "^https://.+", message = "LRS endpoint must use HTTPS")
        String endpointUrl,

        @NotBlank(message = "Auth type is required")
        @Pattern(regexp = "basic|bearer", message = "Auth type must be basic or bearer")
        String authType,

        String username,
        String password,
        String bearerToken,
        boolean enabled
) {}
