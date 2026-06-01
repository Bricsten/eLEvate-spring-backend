package com.scorm.elevate.dtos.certificate;

import java.time.LocalDate;

public record UpdateCertificateRequestDto(
        String templateKey,
        String recipientName,
        String courseName,
        LocalDate issueDate
) {}
