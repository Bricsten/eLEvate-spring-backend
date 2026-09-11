package com.scorm.elevate.dtos.certificate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Withdraws a certificate.
 *
 * <p>The reason is required because it is shown to whoever checks the
 * certificate: "revoked" with no explanation invites the holder to claim the
 * checker is wrong.
 */
public record RevokeCertificateRequestDto(
        @NotBlank(message = "A reason is required; it is shown to anyone who checks this certificate")
        @Size(max = 500, message = "A reason can be at most 500 characters")
        String reason
) {}
