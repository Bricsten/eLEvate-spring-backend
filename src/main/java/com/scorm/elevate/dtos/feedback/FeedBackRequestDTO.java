package com.scorm.elevate.dtos.feedback;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record FeedBackRequestDTO(
		
		@NotBlank(message = "Full name is required")
		String fullName,
		
		@NotBlank(message = "Email is required")
		@Email(message = "Invalid email format")
		String email,
		
		@NotBlank(message = "Message is required")
		String message

) {
}