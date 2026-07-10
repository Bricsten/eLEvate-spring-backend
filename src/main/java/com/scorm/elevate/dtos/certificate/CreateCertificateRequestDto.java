package com.scorm.elevate.dtos.certificate;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;

public record CreateCertificateRequestDto(
        @NotBlank(message = "Template key is required")
        String templateKey,

        @NotBlank(message = "Recipient name is required")
        String recipientName,

        @NotBlank(message = "Course name is required")
        String courseName,

        LocalDate issueDate
) {}
