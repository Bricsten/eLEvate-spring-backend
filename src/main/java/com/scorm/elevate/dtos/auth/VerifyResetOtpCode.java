package com.scorm.elevate.dtos.auth;
import jakarta.validation.constraints.NotBlank;
public record VerifyResetOtpCode(
		@NotBlank(message = "optCode is required")
		String otpCode
) {
}
