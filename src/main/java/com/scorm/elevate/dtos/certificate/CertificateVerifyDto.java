package com.scorm.elevate.dtos.certificate;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Public verification result for a certificate number (no sensitive data).
 *
 * <p>The answer used to be only valid or not, so a withdrawn certificate had to
 * be deleted to stop verifying -- and a deleted one reports as unknown, which
 * looks exactly like a typo. Somebody checking could not tell "this was revoked"
 * from "you mistyped it", and the holder could claim the checker was broken.
 */
public record CertificateVerifyDto(
        boolean valid,
        String certificateNumber,
        String recipientName,
        String courseName,
        LocalDate issueDate,

        /** True when the number is real but the certificate has been withdrawn. */
        boolean revoked,
        Instant revokedAt,
        String revocationReason
) {}
