package com.scorm.elevate.dtos.certificate;

import jakarta.validation.constraints.NotBlank;

/** Body for an external learner claiming their certificate. */
public record IssueExternalCertificateRequestDto(
        @NotBlank(message = "Claim token is required") String claimToken,
        @NotBlank(message = "Your name is required") String learnerName
) {}
