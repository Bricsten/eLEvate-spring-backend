package com.scorm.elevate.service.scormPackageFeaturesService;

import com.scorm.elevate.dtos.scormPackageFeatures.PackageFeaturesDto;
import com.scorm.elevate.entity.scormPackageFeatures.ScormPackageFeatures;
import com.scorm.elevate.entity.scormRegistration.ScormRegistration;
import com.scorm.elevate.exception.unAuthorizedException.UnAuthorizedException;
import com.scorm.elevate.repository.scormPackageFeaturesRepository.ScormPackageFeaturesRepository;
import com.scorm.elevate.repository.scormRegistrationRepository.ScormRegistrationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Reads/writes the per-package xAPI activity settings. The package fetches these live
 * (authenticated by its registration token), and admins edit them per course.
 */
@Service
@RequiredArgsConstructor
public class ScormPackageFeaturesService {

    private final ScormPackageFeaturesRepository featuresRepository;
    private final ScormRegistrationRepository scormRegistrationRepository;

    /** Called by an exported package at runtime — resolves its registration to the settings. */
    @Transactional(readOnly = true)
    public PackageFeaturesDto getForRegistration(UUID registrationId, String token) {
        if (registrationId == null || token == null || token.isBlank()) {
            throw new UnAuthorizedException("Missing registration or token");
        }
        ScormRegistration registration = scormRegistrationRepository.findById(registrationId)
                .orElseThrow(() -> new UnAuthorizedException("Invalid registration"));
        if (registration.getIngestToken() == null || !registration.getIngestToken().equals(token)) {
            throw new UnAuthorizedException("Invalid registration token");
        }
        return toDto(featuresRepository.findById(registration.getScormContentId()).orElse(null));
    }

    @Transactional(readOnly = true)
    public PackageFeaturesDto getForContent(UUID scormContentId) {
        return toDto(featuresRepository.findById(scormContentId).orElse(null));
    }

    @Transactional
    public PackageFeaturesDto upsert(UUID scormContentId, PackageFeaturesDto dto) {
        ScormPackageFeatures features = featuresRepository.findById(scormContentId)
                .orElseGet(() -> ScormPackageFeatures.builder().scormContentId(scormContentId).build());
        features.setCertificateEnabled(dto.certificateEnabled());
        features.setParticipationEnabled(dto.participationEnabled());
        features.setParticipationPrompt(trimToNull(dto.participationPrompt()));
        features.setSubmissionEnabled(dto.submissionEnabled());
        features.setSubmissionLabel(trimToNull(dto.submissionLabel()));
        features.setSubmissionUrl(trimToNull(dto.submissionUrl()));
        return toDto(featuresRepository.save(features));
    }

    private PackageFeaturesDto toDto(ScormPackageFeatures features) {
        if (features == null) {
            return PackageFeaturesDto.defaults();
        }
        return new PackageFeaturesDto(
                features.isCertificateEnabled(),
                features.isParticipationEnabled(),
                features.getParticipationPrompt(),
                features.isSubmissionEnabled(),
                features.getSubmissionLabel(),
                features.getSubmissionUrl()
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
