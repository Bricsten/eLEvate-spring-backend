package com.scorm.elevate.dtos.payment;

import com.scorm.elevate.enums.CurrencyType;
import com.scorm.elevate.enums.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Schema(description = "Response returned after initiating or querying a Stripe payment")
public record PaymentResponse(
		
		@Schema(description = "Unique internal ID of the payment", example = "9f8e7d6c-aaaa-bbbb-cccc-ddddeeeeffff")
		UUID id,
		
		@Schema(description = "ID of the student who made the payment", example = "f47ac10b-58cc-4372-a567-0e02b2c3d479")
		UUID studentId,
		
		@Schema(description = "Full name of the student", example = "Jane Doe")
		String studentName,
		
		@Schema(
				description = "Stripe PaymentIntent ID. Use this to track or refund the charge via the Stripe dashboard.",
				example = "pi_3OdXyZ2eZvKYlo2C1234ABCD"
		)
		String stripePaymentIntentId,
		
		@Schema(
				description = "Stripe Checkout Session ID. Redirect the student to Stripe Hosted Checkout using this.",
				example = "cs_test_a1B2c3D4e5F6g7H8"
		)
		String stripeSessionId,
		
		@Schema(
				description = "Stripe Hosted Checkout URL. Redirect the student's browser here to complete payment.",
				example = "https://checkout.stripe.com/pay/cs_test_a1B2c3D4e5F6g7H8"
		)
		String checkoutUrl,
		
		@Schema(
				description = "Current status of the payment",
				example = "PENDING",
				allowableValues = {"PENDING", "SUCCEEDED", "FAILED", "REFUNDED", "CANCELLED"}
		)
		PaymentStatus status,
		
		@Schema(description = "Currency used for this payment", example = "USD")
		CurrencyType currency,
		
		@Schema(description = "Total amount charged", example = "149.97")
		BigDecimal amount,
		
		@Schema(description = "Timestamp when the payment record was created")
		Instant createdAt,
		
		@Schema(description = "Timestamp of the most recent status update")
		Instant updatedAt
) {}