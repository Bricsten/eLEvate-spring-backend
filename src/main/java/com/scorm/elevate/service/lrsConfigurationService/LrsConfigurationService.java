package com.scorm.elevate.service.lrsConfigurationService;

import com.scorm.elevate.dtos.lrsConfiguration.LrsConfigurationRequestDto;
import com.scorm.elevate.dtos.lrsConfiguration.LrsConfigurationResponseDto;
import com.scorm.elevate.dtos.lrsConfiguration.LrsTestConnectionResponseDto;
import com.scorm.elevate.entity.lrsConfiguration.LrsConfiguration;
import com.scorm.elevate.repository.lrsConfigurationRepository.LrsConfigurationRepository;
import com.scorm.elevate.utils.secretEncryption.SecretEncryption;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LrsConfigurationService {

    private final LrsConfigurationRepository lrsConfigurationRepository;
    private final SecretEncryption secretEncryption;
    private final XapiLrsClient xapiLrsClient;

    @Transactional(readOnly = true)
    public LrsConfigurationResponseDto getConfiguration() {
        return lrsConfigurationRepository.findFirstByOrderByCreatedAtAsc()
                .map(LrsConfigurationResponseDto::fromEntity)
                .orElse(null);
    }

    @Transactional
    public LrsConfigurationResponseDto upsertConfiguration(LrsConfigurationRequestDto request) {
        LrsConfiguration config = lrsConfigurationRepository.findFirstByOrderByCreatedAtAsc()
                .orElseGet(LrsConfiguration::new);

        config.setEndpointUrl(normalizeEndpoint(request.endpointUrl()));
        config.setAuthType(request.authType());
        config.setUsername(request.username());
        config.setEnabled(request.enabled());

        if ("basic".equalsIgnoreCase(request.authType())) {
            config.setBearerTokenEncrypted(null);
            if (request.password() != null && !request.password().isBlank()) {
                config.setPasswordEncrypted(secretEncryption.encrypt(request.password()));
            }
        } else if ("bearer".equalsIgnoreCase(request.authType())) {
            config.setUsername(null);
            config.setPasswordEncrypted(null);
            if (request.bearerToken() != null && !request.bearerToken().isBlank()) {
                config.setBearerTokenEncrypted(secretEncryption.encrypt(request.bearerToken()));
            }
        }

        return LrsConfigurationResponseDto.fromEntity(lrsConfigurationRepository.save(config));
    }

    @Transactional
    public LrsTestConnectionResponseDto testConnection(LrsConfigurationRequestDto request) {
        LrsTestConnectionResponseDto result = xapiLrsClient.testConnection(
                normalizeEndpoint(request.endpointUrl()),
                request.authType(),
                request.username(),
                request.password(),
                request.bearerToken()
        );

        lrsConfigurationRepository.findFirstByOrderByCreatedAtAsc().ifPresent(config -> {
            config.setLastTestAt(result.testedAt());
            config.setLastTestStatus(result.success() ? "success" : "failed");
            config.setLastTestMessage(result.message());
            lrsConfigurationRepository.save(config);
        });

        return result;
    }

    @Transactional(readOnly = true)
    public LrsConfiguration getActiveConfiguration() {
        return lrsConfigurationRepository.findFirstByOrderByCreatedAtAsc()
                .filter(config -> Boolean.TRUE.equals(config.getEnabled()))
                .orElse(null);
    }

    public String decryptPassword(LrsConfiguration config) {
        return secretEncryption.decrypt(config.getPasswordEncrypted());
    }

    public String decryptBearerToken(LrsConfiguration config) {
        return secretEncryption.decrypt(config.getBearerTokenEncrypted());
    }

    private static String normalizeEndpoint(String endpoint) {
        if (endpoint == null) {
            return null;
        }
        String trimmed = endpoint.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }
}
