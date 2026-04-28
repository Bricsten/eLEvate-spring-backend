package com.scorm.elevate.dtos.cart;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Represents a single course item inside a shopping cart")
public record CartItemResponse(
		
		@Schema(description = "Unique ID of this cart item", example = "b1a2c3d4-1111-2222-3333-444455556666")
		UUID id,
		
		@Schema(description = "ID of the course in this cart item", example = "3fa85f64-5717-4562-b3fc-2c963f66afa6")
		UUID courseId,
		
		@Schema(description = "Title of the course", example = "Advanced Spring Boot Development")
		String courseTitle,
		
		@Schema(description = "Course thumbnail URL", example = "https://cdn.elevate.io/thumbnails/spring-boot.png")
		String courseThumbnail,
		
		@Schema(description = "Price of the course at the time it was added to the cart", example = "49.99")
		BigDecimal priceSnapshot
) {}