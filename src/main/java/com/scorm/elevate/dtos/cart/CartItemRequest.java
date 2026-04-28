package com.scorm.elevate.dtos.cart;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

@Schema(description = "Request payload for adding a course to the shopping cart")
public record CartItemRequest(
		
		@Schema(
				description = "UUID of the course to add to the cart",
				example = "3fa85f64-5717-4562-b3fc-2c963f66afa6",
				requiredMode = Schema.RequiredMode.REQUIRED
		)
		@NotNull(message = "Course ID must not be null")
		UUID courseId
) {}