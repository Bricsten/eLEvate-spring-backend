package com.scorm.elevate.service.scormRegistrationService;

import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.entity.scormRegistration.ScormRegistration;
import com.scorm.elevate.repository.scormRegistrationRepository.ScormRegistrationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class ScormRegistrationService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final ScormRegistrationRepository scormRegistrationRepository;

    @Transactional
    public ScormRegistration issueRegistration(ScormContent content, String issuedTo) {
        ScormRegistration registration = ScormRegistration.builder()
                .scormContentId(content.getId())
                .versionNumber(content.getPackageVersion() != null ? content.getPackageVersion() : 1)
                .issuedTo(issuedTo)
                .ingestToken(generateIngestToken())
                .build();
        return scormRegistrationRepository.save(registration);
    }

    private static String generateIngestToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
