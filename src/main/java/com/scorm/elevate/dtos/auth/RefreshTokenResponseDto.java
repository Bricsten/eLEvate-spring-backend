package com.scorm.elevate.dtos.auth;
import java.time.Instant;
public record RefreshTokenResponseDto(
        String accessToken,
        String refreshToken,
        Instant accessTokenExpirationDate,
        Instant refreshTokenExpirationDate
) {}
