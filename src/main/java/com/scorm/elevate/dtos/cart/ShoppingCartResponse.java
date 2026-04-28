package com.scorm.elevate.dtos.cart;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Schema(description = "Full representation of a student's shopping cart")
public record ShoppingCartResponse(
		
		@Schema(description = "Unique ID of the cart", example = "a1b2c3d4-0000-1111-2222-333344445555")
		UUID id,
		
		@Schema(description = "ID of the student who owns this cart", example = "f47ac10b-58cc-4372-a567-0e02b2c3d479")
		UUID studentId,
		
		@Schema(description = "Full name of the student", example = "Jane Doe")
		String studentName,
		
		@Schema(description = "List of course items currently in the cart")
		List<CartItemResponse> items,
		
		@Schema(description = "Total price of all items in the cart at their snapshot prices", example = "149.97")
		BigDecimal totalPrice,
		
		@Schema(description = "Total number of courses in the cart", example = "3")
		int itemCount,
		
		@Schema(description = "Timestamp when the cart was first created")
		Instant createdAt,
		
		@Schema(description = "Timestamp when the cart was last modified")
		Instant updatedAt
) {}