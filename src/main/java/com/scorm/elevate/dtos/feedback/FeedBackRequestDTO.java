package com.scorm.elevate.dtos.feedback;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record FeedBackRequestDTO(
		
		@NotBlank(message = "Full name is required")
		String fullName,
		
		@NotBlank(message = "Email is required")
		@Email(message = "Invalid email format")
		String email,

		String courseId,

		String courseTitle,

		/** Set when the report was made from inside a lesson. */
		String lessonId,

		String lessonTitle,

		/** BROKEN_MEDIA, CONTENT_ERROR, QUIZ_PROBLEM or OTHER. */
		String category,
		
		@NotBlank(message = "Message is required")
		String message

) {
}
