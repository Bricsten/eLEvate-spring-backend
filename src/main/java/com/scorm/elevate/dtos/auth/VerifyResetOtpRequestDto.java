package com.scorm.elevate.dtos.auth;
import jakarta.validation.constraints.*;
public record VerifyResetOtpRequestDto(
		@NotBlank(message = "OTP code is required")
		@Size(min = 6, max = 6, message = "OTP must be 6 digits")
		String otpCode
) {}