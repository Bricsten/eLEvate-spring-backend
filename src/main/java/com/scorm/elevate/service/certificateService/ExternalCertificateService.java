package com.scorm.elevate.service.certificateService;

import com.scorm.elevate.dtos.certificate.CertificateResponseDto;
import com.scorm.elevate.dtos.certificate.CertificateVerifyDto;
import com.scorm.elevate.dtos.certificate.ClaimInfoDto;
import com.scorm.elevate.dtos.certificate.ClaimLinkResponseDto;
import com.scorm.elevate.entity.certificate.Certificate;
import com.scorm.elevate.entity.scormContent.ScormContent;
import com.scorm.elevate.entity.scormRegistration.ScormRegistration;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.unAuthorizedException.UnAuthorizedException;
import com.scorm.elevate.repository.certificateRepository.CertificateRepository;
import com.scorm.elevate.repository.scormContentRepository.ScormContentRepository;
import com.scorm.elevate.repository.scormRegistrationRepository.ScormRegistrationRepository;
import com.scorm.elevate.service.scormPackageFeaturesService.ScormPackageFeaturesService;
import com.scorm.elevate.service.xapiService.XapiEmitterService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

/**
 * External-learner certificate flow: a learner who completed a downloaded package on
 * another LMS claims a certificate. The package mints a signed claim link on completion;
 * the learner opens it, enters their name, and eLEvate issues the certificate (reusing the
 * normal certificate engine) and emits the Edge `earned` statement.
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class ExternalCertificateService {

    private static final String EARNED_VERB = "http://adlnet.gov/expapi/verbs/earned";
    private static final String SOURCE_TYPE = "EXTERNAL_SCORM";

    private final ScormRegistrationRepository scormRegistrationRepository;
    private final ScormContentRepository scormContentRepository;
    private final CertificateRepository certificateRepository;
    private final CertificateService certificateService;
    private final CertificateClaimTokenService claimTokenService;
    private final ScormPackageFeaturesService scormPackageFeaturesService;
    private final XapiEmitterService xapiEmitterService;

    @Value("${app.frontend-base-url:http://localhost:3000}")
    private String frontendBaseUrl;

    /** Called by the package on completion (authenticated by the registration ingest token). */
    @Transactional(readOnly = true)
    public ClaimLinkResponseDto mintClaimLink(UUID registrationId, String token) {
        ScormRegistration registration = authorizeRegistration(registrationId, token);
        if (!scormPackageFeaturesService.getForContent(registration.getScormContentId()).certificateEnabled()) {
            throw new BadRequestException("Certificates are not enabled for this package.");
        }
        String claimToken = claimTokenService.mint(registration.getId(), registration.getScormContentId());
        String base = frontendBaseUrl != null ? frontendBaseUrl.trim().replaceAll("/+$", "") : "";
        return new ClaimLinkResponseDto(base + "/claim?token=" + claimToken);
    }

    /** Prefill data for the claim page — course + date come from the server, never the URL. */
    @Transactional(readOnly = true)
    public ClaimInfoDto getClaimInfo(String claimToken) {
        CertificateClaimTokenService.ClaimData claim = claimTokenService.validate(claimToken);
        return new ClaimInfoDto(resolveCourseTitle(claim.scormContentId()), LocalDate.now());
    }

    /** The learner submits their name → issue the certificate and emit `earned`. */
    @Transactional
    public CertificateResponseDto issue(String claimToken, String learnerName) {
        CertificateClaimTokenService.ClaimData claim = claimTokenService.validate(claimToken);
        String name = learnerName != null ? learnerName.trim() : "";
        if (name.isBlank()) {
            throw new BadRequestException("Your name is required to generate the certificate.");
        }

        ScormRegistration registration = scormRegistrationRepository.findById(claim.registrationId())
                .orElseThrow(() -> new BadRequestException("This certificate link is no longer valid."));
        String courseTitle = resolveCourseTitle(claim.scormContentId());

        CertificateResponseDto certificate = certificateService.issueCertificateForCompletion(
                name, courseTitle, LocalDate.now(), null, null, SOURCE_TYPE, registration.getId());

        xapiEmitterService.emit(
                claim.scormContentId(),
                registration.getVersionNumber(),
                registration.getId(),
                EARNED_VERB,
                "earned",
                name,
                null,
                courseTitle,
                true,
                null,
                true
        );

        return certificate;
    }

    /** Public: confirm a certificate number is genuine. */
    @Transactional(readOnly = true)
    public CertificateVerifyDto verify(String certificateNumber) {
        return certificateRepository.findByCertificateNumber(certificateNumber)
                .map(cert -> {
                    boolean revoked = cert.getRevokedAt() != null;

                    // A revoked certificate still verifies as a real number, and says
                    // so. Deleting it instead made the number report as unknown --
                    // indistinguishable from a typo, and no proof it ever existed.
                    return new CertificateVerifyDto(
                            !revoked,
                            cert.getCertificateNumber(),
                            cert.getRecipientName(),
                            cert.getCourseName(),
                            cert.getIssueDate(),
                            revoked,
                            cert.getRevokedAt(),
                            revoked ? cert.getRevocationReason() : null
                    );
                })
                .orElse(new CertificateVerifyDto(
                        false, certificateNumber, null, null, null, false, null, null
                ));
    }

    private ScormRegistration authorizeRegistration(UUID registrationId, String token) {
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

    private String resolveCourseTitle(UUID scormContentId) {
        return scormContentRepository.findById(scormContentId)
                .map(ScormContent::getTitle)
                .filter(title -> title != null && !title.isBlank())
                .orElse("Course");
    }
}
