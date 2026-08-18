package com.scorm.elevate.service.participationService;

import com.scorm.elevate.config.minioConfig.MinioConfig;
import com.scorm.elevate.entity.participationSubmission.ParticipationSubmission;
import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.entity.scormPackageFeatures.ScormPackageFeatures;
import com.scorm.elevate.entity.scormRegistration.ScormRegistration;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.unAuthorizedException.UnAuthorizedException;
import com.scorm.elevate.repository.participationSubmissionRepository.ParticipationSubmissionRepository;
import com.scorm.elevate.repository.scormContentRepository.ScormContentRepository;
import com.scorm.elevate.repository.scormPackageFeaturesRepository.ScormPackageFeaturesRepository;
import com.scorm.elevate.repository.scormRegistrationRepository.ScormRegistrationRepository;
import com.scorm.elevate.service.xapiService.XapiEmitterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Handles the in-course "participation" activity: a learner submits a text response and/or
 * a file on an eLEvate page, which we store and report as the Edge `participated` statement.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ParticipationService {

    private static final String PARTICIPATED_VERB = "http://adlnet.gov/expapi/verbs/participated";

    private final ParticipationSubmissionRepository participationSubmissionRepository;
    private final ScormRegistrationRepository scormRegistrationRepository;
    private final ScormPackageFeaturesRepository featuresRepository;
    private final ScormContentRepository scormContentRepository;
    private final MinioConfig minioConfig;
    private final XapiEmitterService xapiEmitterService;

    @Transactional
    public void submit(UUID registrationId, String token, String learnerName, String responseText, MultipartFile file) {
        ScormRegistration registration = authorize(registrationId, token);

        boolean enabled = featuresRepository.findById(registration.getScormContentId())
                .map(ScormPackageFeatures::isParticipationEnabled)
                .orElse(false);
        if (!enabled) {
            throw new BadRequestException("The participation activity is not enabled for this package.");
        }

        boolean hasText = responseText != null && !responseText.isBlank();
        boolean hasFile = file != null && !file.isEmpty();
        if (!hasText && !hasFile) {
            throw new BadRequestException("Please enter a response or attach a file before submitting.");
        }

        String fileUrl = hasFile
                ? minioConfig.uploadDocument(file, "participation", registration.getId().toString())
                : null;

        String name = learnerName != null ? learnerName.trim() : null;
        String actor = name != null && !name.isBlank() ? name : "anonymous";

        ParticipationSubmission submission = ParticipationSubmission.builder()
                .scormContentId(registration.getScormContentId())
                .registrationId(registration.getId())
                .actorIdentifier(actor)
                .learnerName(name)
                .responseText(hasText ? responseText.trim() : null)
                .uploadedFileUrl(fileUrl)
                .build();
        participationSubmissionRepository.save(submission);

        String courseTitle = scormContentRepository.findById(registration.getScormContentId())
                .map(ScormContent::getTitle)
                .filter(t -> t != null && !t.isBlank())
                .orElse("Course");

        xapiEmitterService.emit(
                registration.getScormContentId(),
                registration.getVersionNumber(),
                registration.getId(),
                PARTICIPATED_VERB,
                "participated",
                actor,
                null,
                "Participation: " + courseTitle,
                true,
                null,
                null
        );
    }

    private ScormRegistration authorize(UUID registrationId, String token) {
        if (registrationId == null || token == null || token.isBlank()) {
            throw new UnAuthorizedException("Missing registration or token");
        }
        ScormRegistration registration = scormRegistrationRepository.findById(registrationId)
                .orElseThrow(() -> new UnAuthorizedException("Invalid registration"));
        if (registration.getIngestToken() == null || !registration.getIngestToken().equals(token)) {
            throw new UnAuthorizedException("Invalid registration token");
        }
        return registration;
    }
}
