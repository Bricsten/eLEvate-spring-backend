package com.scorm.elevate.dtos.certificate;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record CertificateResponseDto(
        UUID id,
        String certificateNumber,

        /** Set when the certificate has been withdrawn; null while it stands. */
        Instant revokedAt,
        String revocationReason,

        String recipientName,
        String courseName,
        Long completionDurationMinutes,
        UUID learnerId,
        String sourceType,
        UUID sourceId,
        LocalDate issueDate,
        String templateKey,
        String templateImageUrl,
        Integer canvasWidth,
        Integer canvasHeight,
        Integer certificateTitleX,
        Integer certificateTitleY,
        Integer certificateTitleFontSize,
        Integer awardedToX,
        Integer awardedToY,
        Integer awardedToFontSize,
        Integer recipientNameX,
        Integer recipientNameY,
        Integer recipientRuleX,
        Integer recipientRuleY,
        Integer recipientRuleWidth,
        Integer completionTextX,
        Integer completionTextY,
        Integer completionTextFontSize,
        Integer issueDateX,
        Integer issueDateY,
        Integer courseNameX,
        Integer courseNameY,
        String fontFamily,
        Integer recipientFontSize,
        Integer issueDateFontSize,
        Integer courseFontSize,
        String fontColor,
        String textAlign,
        String renderedImageUrl,
        String pdfUrl,
        Instant createdAt,
        Instant updatedAt
) {}
