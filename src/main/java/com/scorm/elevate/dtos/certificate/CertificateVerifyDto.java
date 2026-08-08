package com.scorm.elevate.dtos.certificate;

import java.time.LocalDate;

/** Public verification result for a certificate number (no sensitive data). */
public record CertificateVerifyDto(
        boolean valid,
        String certificateNumber,
        String recipientName,
        String courseName,
        LocalDate issueDate
) {}
