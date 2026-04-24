package com.scorm.elevate.dtos.review;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.util.UUID;

@Schema(description = "Request payload for creating a review")
public record CreateReviewRequestDto(
		
		@NotNull(message = "Student ID is required")
		@Schema(
				description = "UUID of the student submitting the review",
				example = "3fa85f64-5717-4562-b3fc-2c963f66afa6",
				requiredMode = Schema.RequiredMode.REQUIRED
		)
		UUID studentId,
		
		@NotNull(message = "Course ID is required")
		@Schema(
				description = "UUID of the course to be submitted",
				example = "3fa85f64-5717-4562-b3fc-2c963f66afa6",
				requiredMode = Schema.RequiredMode.REQUIRED
		)
		UUID courseId,
		
		@Size(max = 500, message = "Image URL must not exceed 500 characters")
		@Schema(
				description = "Optional URL of an image attached to the review",
				example = "https://cdn.example.com/images/review.png"
		)
		String imageURL,
		
		@NotBlank(message = "Description is required")
		@Size(min = 10, max = 1000, message = "Description must be between 10 and 1000 characters")
		@Schema(
				description = "Written review content",
				example = "This course was extremely well structured and easy to follow.",
				requiredMode = Schema.RequiredMode.REQUIRED
		)
		String description,
		
		@NotNull(message = "Rating is required")
		@Min(value = 1, message = "Rating must be at least 1")
		@Max(value = 5, message = "Rating must not exceed 5")
		@Schema(
				description = "Star rating between 1 and 5",
				example = "4",
				minimum = "1",
				maximum = "5",
				requiredMode = Schema.RequiredMode.REQUIRED
		)
		Integer rating

) {}