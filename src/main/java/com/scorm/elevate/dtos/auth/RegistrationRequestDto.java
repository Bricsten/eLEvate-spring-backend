package com.scorm.elevate.dtos.auth;
import com.scorm.elevate.enums.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
public record RegistrationRequestDto(
		
		@NotBlank(message = "First name is required")
		@Size(min = 2, max = 50, message = "First name must be between 2 and 50 characters")
		String firstName,
		
		@NotBlank(message = "Last name is required")
		@Size(min = 2, max = 50, message = "Last name must be between 2 and 50 characters")
		String lastName,
		
		@NotBlank(message = "Email is required")
		@Email(message = "Email must be valid")
		String email,
		
		@NotNull (message = "User role must be provided")
		UserRole role
) {}