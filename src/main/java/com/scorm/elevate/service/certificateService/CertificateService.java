package com.scorm.elevate.service.certificateService;
import com.scorm.elevate.dtos.certificate.CertificateResponseDto;
import com.scorm.elevate.dtos.certificate.CertificateTemplateResponseDto;
import com.scorm.elevate.dtos.certificate.CreateCertificateRequestDto;
import com.scorm.elevate.dtos.certificate.UpdateCertificateRequestDto;
import com.scorm.elevate.dtos.certificate.UpdateCertificateTemplateRequestDto;
import com.scorm.elevate.entity.certificate.Certificate;
import com.scorm.elevate.entity.certificate.CertificateTemplate;
import com.scorm.elevate.entity.profile.Profile;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.mappers.certificateMapper.CertificateMapper;
import com.scorm.elevate.repository.certificateRepository.CertificateRepository;
import com.scorm.elevate.repository.certificateRepository.CertificateTemplateRepository;
import com.scorm.elevate.repository.profileRepository.ProfileRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Slf4j
@RequiredArgsConstructor
public class CertificateService {

    private static final DateTimeFormatter CERTIFICATE_NUMBER_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private final CertificateRepository certificateRepository;
    private final CertificateTemplateRepository certificateTemplateRepository;
    private final ProfileRepository profileRepository;
    private final UserRepository userRepository;
    private final CertificateMapper certificateMapper;
    private final com.scorm.elevate.service.auditService.AuditService auditService;

    /**
     * Withdraws a certificate without destroying the record.
     *
     * <p>The only way to undo one was to delete it, which makes the public
     * verification URL report the number as unknown -- indistinguishable from a
     * typo, and no proof the certificate ever existed. It matters now more than
     * it did: quizzes were marked in the browser until today and the score taken
     * on trust, so certificates already issued may rest on marks nobody earned.
     */
    @Transactional
    public CertificateResponseDto revoke(UUID id, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BadRequestException(
                    "Give a reason. It is shown to anyone who checks this certificate."
            );
        }

        Certificate certificate = certificateRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Certificate not found with id: " + id));

        if (certificate.getRevokedAt() == null) {
            certificate.setRevokedAt(java.time.Instant.now());
            certificate.setRevokedById(currentUserId());
            certificate.setRevocationReason(reason.trim());
            certificateRepository.save(certificate);

            // Withdrawing somebody's proof of achievement, with the reason that
            // will be shown to anyone who checks it.
            auditService.record(
                    com.scorm.elevate.service.auditService.AuditService.CERTIFICATE_REVOKED,
                    "CERTIFICATE",
                    certificate.getId(),
                    certificate.getCertificateNumber() + " — " + certificate.getRecipientName(),
                    reason.trim()
            );

            log.info("Certificate {} revoked", certificate.getCertificateNumber());
        }

        return certificateMapper.toResponseDto(certificate);
    }

    /** Puts a certificate back, for one withdrawn in error. */
    @Transactional
    public CertificateResponseDto restore(UUID id) {
        Certificate certificate = certificateRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Certificate not found with id: " + id));

        certificate.setRevokedAt(null);
        certificate.setRevokedById(null);
        certificate.setRevocationReason(null);
        certificateRepository.save(certificate);

        log.info("Certificate {} restored", certificate.getCertificateNumber());
        return certificateMapper.toResponseDto(certificate);
    }

    private UUID currentUserId() {
        var authentication = org.springframework.security.core.context.SecurityContextHolder
                                     .getContext().getAuthentication();
        if (authentication == null || authentication.getName() == null) {
            return null;
        }
        return userRepository.findByEmail(authentication.getName())
                       .map(com.scorm.elevate.entity.user.User::getId)
                       .orElse(null);
    }

    @Transactional(readOnly = true)
    public List<CertificateTemplateResponseDto> listTemplates() {
        return certificateTemplateRepository.findAllByOrderByDisplayNameAsc()
                .stream()
                .map(certificateMapper::toTemplateResponseDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public CertificateTemplateResponseDto fetchTemplateByKey(String templateKey) {
        CertificateTemplate template = getTemplateEntity(templateKey);
        return certificateMapper.toTemplateResponseDto(template);
    }

    @Transactional
    public CertificateTemplateResponseDto updateTemplate(String templateKey, UpdateCertificateTemplateRequestDto request) {
        CertificateTemplate template = getTemplateEntity(templateKey);
        template.setDisplayName(request.displayName());
        template.setTemplateImageUrl(request.templateImageUrl());
        template.setCanvasWidth(request.canvasWidth());
        template.setCanvasHeight(request.canvasHeight());
        template.setCertificateTitleX(request.certificateTitleX());
        template.setCertificateTitleY(request.certificateTitleY());
        template.setCertificateTitleFontSize(request.certificateTitleFontSize());
        template.setAwardedToX(request.awardedToX());
        template.setAwardedToY(request.awardedToY());
        template.setAwardedToFontSize(request.awardedToFontSize());
        template.setRecipientNameX(request.recipientNameX());
        template.setRecipientNameY(request.recipientNameY());
        template.setRecipientRuleX(request.recipientRuleX());
        template.setRecipientRuleY(request.recipientRuleY());
        template.setRecipientRuleWidth(request.recipientRuleWidth());
        template.setCompletionTextX(request.completionTextX());
        template.setCompletionTextY(request.completionTextY());
        template.setCompletionTextFontSize(request.completionTextFontSize());
        template.setIssueDateX(request.issueDateX());
        template.setIssueDateY(request.issueDateY());
        template.setCourseNameX(request.courseNameX());
        template.setCourseNameY(request.courseNameY());
        template.setFontFamily(request.fontFamily());
        template.setRecipientFontSize(request.recipientFontSize());
        template.setIssueDateFontSize(request.issueDateFontSize());
        template.setCourseFontSize(request.courseFontSize());
        template.setFontColor(request.fontColor());
        template.setTextAlign(request.textAlign());
        if (request.active() != null) {
            template.setActive(request.active());
        }

        CertificateTemplate saved = certificateTemplateRepository.save(template);
        return certificateMapper.toTemplateResponseDto(saved);
    }

    @Transactional(readOnly = true)
    public List<CertificateResponseDto> listCertificates() {
        return certificateRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(certificateMapper::toResponseDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CertificateResponseDto> listCertificatesForCurrentLearner() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || authentication.getName() == null || authentication.getName().isBlank()) {
            return List.of();
        }

        String email = authentication.getName().trim();
        Optional<User> learner = userRepository.findByEmail(email);
        if (learner.isPresent()) {
            List<CertificateResponseDto> learnerCertificates = certificateRepository
                    .findAllByLearnerIdOrderByCreatedAtDesc(learner.get().getId())
                    .stream()
                    .map(certificateMapper::toResponseDto)
                    .toList();
            if (!learnerCertificates.isEmpty()) {
                return learnerCertificates;
            }
        }

        Optional<Profile> profile = profileRepository.findByEmail(email);
        if (profile.isEmpty()) {
            return List.of();
        }

        String learnerFullName = Optional.ofNullable(profile.get().getFullName()).map(String::trim).orElse("");
        if (learnerFullName.isBlank()) {
            return List.of();
        }

        return certificateRepository.findAllByRecipientNameIgnoreCaseOrderByCreatedAtDesc(learnerFullName)
                .stream()
                .map(certificateMapper::toResponseDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public CertificateResponseDto fetchCertificateById(UUID id) {
        Certificate certificate = certificateRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Certificate not found with ID: " + id));
        return certificateMapper.toResponseDto(certificate);
    }

    @Transactional
    public CertificateResponseDto createCertificate(CreateCertificateRequestDto request) {
        CertificateTemplate template = getTemplateEntity(request.templateKey());
        LocalDate issueDate = request.issueDate() != null ? request.issueDate() : LocalDate.now();

        Certificate certificate = Certificate.builder()
                .certificateNumber(generateCertificateNumber(issueDate))
                .recipientName(request.recipientName().trim())
                .courseName(request.courseName().trim())
                .completionDurationMinutes(null)
                .issueDate(issueDate)
                .templateKey(template.getTemplateKey())
                .templateImageUrl(template.getTemplateImageUrl())
                .canvasWidth(template.getCanvasWidth())
                .canvasHeight(template.getCanvasHeight())
                .certificateTitleX(template.getCertificateTitleX())
                .certificateTitleY(template.getCertificateTitleY())
                .certificateTitleFontSize(template.getCertificateTitleFontSize())
                .awardedToX(template.getAwardedToX())
                .awardedToY(template.getAwardedToY())
                .awardedToFontSize(template.getAwardedToFontSize())
                .recipientNameX(template.getRecipientNameX())
                .recipientNameY(template.getRecipientNameY())
                .recipientRuleX(template.getRecipientRuleX())
                .recipientRuleY(template.getRecipientRuleY())
                .recipientRuleWidth(template.getRecipientRuleWidth())
                .completionTextX(template.getCompletionTextX())
                .completionTextY(template.getCompletionTextY())
                .completionTextFontSize(template.getCompletionTextFontSize())
                .issueDateX(template.getIssueDateX())
                .issueDateY(template.getIssueDateY())
                .courseNameX(template.getCourseNameX())
                .courseNameY(template.getCourseNameY())
                .fontFamily(template.getFontFamily())
                .recipientFontSize(template.getRecipientFontSize())
                .issueDateFontSize(template.getIssueDateFontSize())
                .courseFontSize(template.getCourseFontSize())
                .fontColor(template.getFontColor())
                .textAlign(template.getTextAlign())
                .build();

        Certificate saved = certificateRepository.save(certificate);
        return certificateMapper.toResponseDto(saved);
    }

    @Transactional
    public CertificateResponseDto issueCertificateForCompletion(String recipientName, String courseName, LocalDate issueDate) {
        return issueCertificateForCompletion(recipientName, courseName, issueDate, null, null, null, null);
    }

    @Transactional
    public CertificateResponseDto issueCertificateForCompletion(
            String recipientName,
            String courseName,
            LocalDate issueDate,
            Long completionDurationMinutes,
            UUID learnerId,
            String sourceType,
            UUID sourceId
    ) {
        String normalizedRecipient = Optional.ofNullable(recipientName).map(String::trim).orElse("");
        String normalizedCourse = Optional.ofNullable(courseName).map(String::trim).orElse("");
        LocalDate normalizedIssueDate = issueDate != null ? issueDate : LocalDate.now();
        String normalizedSourceType = Optional.ofNullable(sourceType).map(String::trim).filter(value -> !value.isBlank())
                .map(String::toUpperCase)
                .orElse("");

        if (normalizedRecipient.isBlank()) {
            throw new BadRequestException("Recipient name is required");
        }
        if (normalizedCourse.isBlank()) {
            throw new BadRequestException("Course name is required");
        }

        if (!normalizedSourceType.isBlank() && sourceId != null) {
            Optional<Certificate> existingCertificate = certificateRepository.findFirstBySourceTypeAndSourceId(normalizedSourceType, sourceId);
            if (existingCertificate.isPresent()) {
                Certificate existing = existingCertificate.get();
                if (existing.getCompletionDurationMinutes() == null && completionDurationMinutes != null) {
                    existing.setCompletionDurationMinutes(completionDurationMinutes);
                    return certificateMapper.toResponseDto(certificateRepository.save(existing));
                }
                return certificateMapper.toResponseDto(existing);
            }
        }

        Optional<Certificate> existingCertificate = certificateRepository
                .findFirstByRecipientNameIgnoreCaseAndCourseNameIgnoreCaseAndIssueDateOrderByCreatedAtDesc(
                        normalizedRecipient,
                        normalizedCourse,
                        normalizedIssueDate
                );
        if (existingCertificate.isPresent()) {
            Certificate existing = existingCertificate.get();
            if (existing.getCompletionDurationMinutes() == null && completionDurationMinutes != null) {
                existing.setCompletionDurationMinutes(completionDurationMinutes);
                return certificateMapper.toResponseDto(certificateRepository.save(existing));
            }
            return certificateMapper.toResponseDto(existing);
        }

        CertificateTemplate template = resolveActiveTemplate();
        Certificate certificate = Certificate.builder()
                .certificateNumber(generateCertificateNumber(normalizedIssueDate))
                .recipientName(normalizedRecipient)
                .courseName(normalizedCourse)
                .completionDurationMinutes(completionDurationMinutes)
                .learnerId(learnerId)
                .sourceType(normalizedSourceType.isBlank() ? null : normalizedSourceType)
                .sourceId(sourceId)
                .issueDate(normalizedIssueDate)
                .templateKey(template.getTemplateKey())
                .templateImageUrl(template.getTemplateImageUrl())
                .canvasWidth(template.getCanvasWidth())
                .canvasHeight(template.getCanvasHeight())
                .certificateTitleX(template.getCertificateTitleX())
                .certificateTitleY(template.getCertificateTitleY())
                .certificateTitleFontSize(template.getCertificateTitleFontSize())
                .awardedToX(template.getAwardedToX())
                .awardedToY(template.getAwardedToY())
                .awardedToFontSize(template.getAwardedToFontSize())
                .recipientNameX(template.getRecipientNameX())
                .recipientNameY(template.getRecipientNameY())
                .recipientRuleX(template.getRecipientRuleX())
                .recipientRuleY(template.getRecipientRuleY())
                .recipientRuleWidth(template.getRecipientRuleWidth())
                .completionTextX(template.getCompletionTextX())
                .completionTextY(template.getCompletionTextY())
                .completionTextFontSize(template.getCompletionTextFontSize())
                .issueDateX(template.getIssueDateX())
                .issueDateY(template.getIssueDateY())
                .courseNameX(template.getCourseNameX())
                .courseNameY(template.getCourseNameY())
                .fontFamily(template.getFontFamily())
                .recipientFontSize(template.getRecipientFontSize())
                .issueDateFontSize(template.getIssueDateFontSize())
                .courseFontSize(template.getCourseFontSize())
                .fontColor(template.getFontColor())
                .textAlign(template.getTextAlign())
                .build();

        Certificate saved = certificateRepository.save(certificate);
        log.info(
                "Issued certificate {} for recipient '{}' and course '{}'{}",
                saved.getCertificateNumber(),
                normalizedRecipient,
                normalizedCourse,
                normalizedSourceType.isBlank() || sourceId == null ? "" : " from " + normalizedSourceType + " " + sourceId
        );
        return certificateMapper.toResponseDto(saved);
    }

    @Transactional
    public CertificateResponseDto updateCertificate(UUID id, UpdateCertificateRequestDto request) {
        Certificate certificate = certificateRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Certificate not found with ID: " + id));

        if (request.templateKey() != null && !request.templateKey().isBlank()) {
            CertificateTemplate template = getTemplateEntity(request.templateKey());
            certificate.setTemplateKey(template.getTemplateKey());
            certificate.setTemplateImageUrl(template.getTemplateImageUrl());
            certificate.setCanvasWidth(template.getCanvasWidth());
            certificate.setCanvasHeight(template.getCanvasHeight());
            certificate.setCertificateTitleX(template.getCertificateTitleX());
            certificate.setCertificateTitleY(template.getCertificateTitleY());
            certificate.setCertificateTitleFontSize(template.getCertificateTitleFontSize());
            certificate.setAwardedToX(template.getAwardedToX());
            certificate.setAwardedToY(template.getAwardedToY());
            certificate.setAwardedToFontSize(template.getAwardedToFontSize());
            certificate.setRecipientNameX(template.getRecipientNameX());
            certificate.setRecipientNameY(template.getRecipientNameY());
            certificate.setRecipientRuleX(template.getRecipientRuleX());
            certificate.setRecipientRuleY(template.getRecipientRuleY());
            certificate.setRecipientRuleWidth(template.getRecipientRuleWidth());
            certificate.setCompletionTextX(template.getCompletionTextX());
            certificate.setCompletionTextY(template.getCompletionTextY());
            certificate.setCompletionTextFontSize(template.getCompletionTextFontSize());
            certificate.setIssueDateX(template.getIssueDateX());
            certificate.setIssueDateY(template.getIssueDateY());
            certificate.setCourseNameX(template.getCourseNameX());
            certificate.setCourseNameY(template.getCourseNameY());
            certificate.setFontFamily(template.getFontFamily());
            certificate.setRecipientFontSize(template.getRecipientFontSize());
            certificate.setIssueDateFontSize(template.getIssueDateFontSize());
            certificate.setCourseFontSize(template.getCourseFontSize());
            certificate.setFontColor(template.getFontColor());
            certificate.setTextAlign(template.getTextAlign());
        }

        if (request.recipientName() != null && !request.recipientName().isBlank()) {
            certificate.setRecipientName(request.recipientName().trim());
        }
        if (request.courseName() != null && !request.courseName().isBlank()) {
            certificate.setCourseName(request.courseName().trim());
        }
        if (request.issueDate() != null) {
            certificate.setIssueDate(request.issueDate());
        }

        Certificate saved = certificateRepository.save(certificate);
        return certificateMapper.toResponseDto(saved);
    }

    @Transactional
    public void deleteCertificate(UUID id) {
        Certificate certificate = certificateRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Certificate not found with ID: " + id));
        certificateRepository.delete(certificate);
    }

    private CertificateTemplate getTemplateEntity(String templateKey) {
        String normalizedKey = templateKey == null ? "" : templateKey.trim();
        if (normalizedKey.isBlank()) {
            throw new BadRequestException("Template key is required");
        }

        return certificateTemplateRepository.findByTemplateKey(normalizedKey)
                .orElseThrow(() -> new NotFoundException("Certificate template not found with key: " + normalizedKey));
    }

    private CertificateTemplate resolveActiveTemplate() {
        return certificateTemplateRepository.findFirstByActiveTrueOrderByUpdatedAtDesc()
                .or(() -> certificateTemplateRepository.findFirstByOrderByUpdatedAtDesc())
                .orElseThrow(() -> new NotFoundException("No certificate template is available"));
    }

    private String generateCertificateNumber(LocalDate issueDate) {
        String prefix = "CERT-" + CERTIFICATE_NUMBER_DATE.format(issueDate);
        String candidate;

        do {
            candidate = prefix + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        } while (certificateRepository.existsByCertificateNumber(candidate));

        return candidate;
    }
}
