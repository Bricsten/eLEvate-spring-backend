package com.scorm.elevate.service.certificateService;

import com.scorm.elevate.exception.badRequestException.BadRequestException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

/**
 * Signs and validates the short-lived JWT that lets an external learner claim a
 * certificate. The token carries only a reference (registration + package) and an
 * expiry — the authoritative certificate data is looked up server-side, never trusted
 * from the token or URL.
 */
@Component
public class CertificateClaimTokenService {

    private static final String TYPE_CLAIM = "type";
    private static final String CERT_CLAIM = "CERT_CLAIM";
    private static final String REG_CLAIM = "reg";
    private static final String SCO_CLAIM = "sco";
    private static final long CLAIM_EXPIRATION_MS = 1000L * 60 * 60 * 72; // 72 hours

    @Value("${jwt.secret-key}")
    private String jwtSecretKey;

    private SecretKey signingKey() {
        byte[] keyBytes = jwtSecretKey.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new BadRequestException("JWT secret key must be at least 32 characters long");
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    public String mint(UUID registrationId, UUID scormContentId) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .claim(TYPE_CLAIM, CERT_CLAIM)
                .claim(REG_CLAIM, registrationId.toString())
                .claim(SCO_CLAIM, scormContentId.toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusMillis(CLAIM_EXPIRATION_MS)))
                .signWith(signingKey())
                .compact();
    }

    public ClaimData validate(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            if (!CERT_CLAIM.equals(claims.get(TYPE_CLAIM, String.class))) {
                throw new BadRequestException("Not a certificate claim token");
            }
            return new ClaimData(
                    UUID.fromString(claims.get(REG_CLAIM, String.class)),
                    UUID.fromString(claims.get(SCO_CLAIM, String.class))
            );
        } catch (JwtException | IllegalArgumentException ex) {
            throw new BadRequestException("This certificate link is invalid or has expired.");
        }
    }

    public record ClaimData(UUID registrationId, UUID scormContentId) {}
}
