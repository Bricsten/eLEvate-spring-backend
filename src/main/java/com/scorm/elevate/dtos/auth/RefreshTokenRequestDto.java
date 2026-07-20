package com.scorm.elevate.dtos.auth;
import jakarta.validation.constraints.NotBlank;
public record RefreshTokenRequestDto(
        @NotBlank(message = "Refresh Token must be provided")
        String refreshToken
) {}
