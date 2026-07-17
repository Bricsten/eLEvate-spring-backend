package com.scorm.elevate.dtos.lrsConfiguration;

import com.scorm.elevate.entity.lrsConfiguration.LrsConfiguration;

import java.time.Instant;
import java.util.UUID;

public record LrsConfigurationResponseDto(
        UUID id,
        String endpointUrl,
        String authType,
        String username,
        boolean hasPassword,
        boolean hasBearerToken,
        boolean enabled,
        Instant lastTestAt,
        String lastTestStatus,
        String lastTestMessage,
        Instant updatedAt
) {
    public static LrsConfigurationResponseDto fromEntity(LrsConfiguration config) {
        return new LrsConfigurationResponseDto(
                config.getId(),
                config.getEndpointUrl(),
                config.getAuthType(),
                config.getUsername(),
                config.getPasswordEncrypted() != null && !config.getPasswordEncrypted().isBlank(),
                config.getBearerTokenEncrypted() != null && !config.getBearerTokenEncrypted().isBlank(),
                Boolean.TRUE.equals(config.getEnabled()),
                config.getLastTestAt(),
                config.getLastTestStatus(),
                config.getLastTestMessage(),
                config.getUpdatedAt()
        );
    }
}
