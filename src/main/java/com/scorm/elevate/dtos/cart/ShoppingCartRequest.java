package com.scorm.elevate.dtos.cart;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

@Schema(description = "Request payload to create or replace a student's cart with a list of courses")
public record ShoppingCartRequest(
		
		@Schema(
				description = "List of course items to include in the cart",
				requiredMode = Schema.RequiredMode.REQUIRED
		)
		@NotEmpty(message = "Cart must contain at least one course")
		@Valid
		List<CartItemRequest> items
) {}