package com.scorm.elevate.dtos.review;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

@Schema(description = "Response payload returned after creating or fetching a review")
public record CreateReviewResponseDto(
		
		@Schema(
				description = "Unique identifier of the review",
				example = "3fa85f64-5717-4562-b3fc-2c963f66afa6"
		)
		UUID id,
		
		@Schema(
				description = "UUID of the student who submitted the review",
				example = "7cf6a1b2-1234-4abc-9def-0123456789ab"
		)
		UUID studentId,
		
		@Schema(
				description = "UUID of the course submitted",
				example = "7cf6a1b2-1234-4abc-9def-0123456789ab"
		)
		UUID courseId,
		
		@Schema(
				description = "Full name of the student who submitted the review",
				example = "Jane Smith"
		)
		String studentName,
		
		@Schema(
				description = "URL of the image attached to the review, if any",
				example = "https://cdn.example.com/images/review.png"
		)
		String imageURL,
		
		@Schema(
				description = "Written review content",
				example = "This course was extremely well structured and easy to follow."
		)
		String description,
		
		@Schema(
				description = "Star rating between 1 and 5",
				example = "4"
		)
		Integer rating,
		
		@Schema(
				description = "Timestamp when the review was created",
				example = "2026-04-24T12:38:44.688135Z"
		)
		Instant createdAt,
		
		@Schema(
				description = "Timestamp when the review was last updated",
				example = "2026-04-24T13:00:00.000000Z"
		)
		Instant updatedAt

) {}