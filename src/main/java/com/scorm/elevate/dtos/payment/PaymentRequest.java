package com.scorm.elevate.dtos.payment;

import com.scorm.elevate.enums.CurrencyType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

@Schema(description = "Request payload to initiate a Stripe payment for the student's cart")
public record PaymentRequest(
		
		@Schema(
				description = "ID of the shopping cart being checked out",
				example = "a1b2c3d4-0000-1111-2222-333344445555",
				requiredMode = Schema.RequiredMode.REQUIRED
		)
		@NotNull(message = "Cart ID must not be null")
		UUID cartId,
		
		@Schema(
				description = "Currency for the payment. Defaults to USD if not specified.",
				example = "USD",
				defaultValue = "USD"
		)
		CurrencyType currency,
		
		@Schema(
				description = "Amount to charge. Must match the cart total — validated server-side against priceSnapshot values.",
				example = "149.97",
				requiredMode = Schema.RequiredMode.REQUIRED
		)
		@NotNull(message = "Amount must not be null")
		@DecimalMin(value = "0.01", message = "Amount must be greater than 0")
		BigDecimal amount,
		
		@Schema(
				description = "Stripe success redirect URL after a successful payment",
				example = "https://app.elevate.io/checkout/success"
		)
		String successUrl,
		
		@Schema(
				description = "Stripe cancel redirect URL if the student aborts checkout",
				example = "https://app.elevate.io/checkout/cancel"
		)
		String cancelUrl
) {}