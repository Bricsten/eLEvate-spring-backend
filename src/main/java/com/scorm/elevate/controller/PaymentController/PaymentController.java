package com.scorm.elevate.controller.PaymentController;
import com.scorm.elevate.dtos.payment.PaymentRequest;
import com.scorm.elevate.dtos.payment.PaymentResponse;
import com.scorm.elevate.exception.globalStripeException.GlobalStripeException;
import com.scorm.elevate.service.paymentService.PaymentService;
import com.stripe.exception.StripeException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/${api.version}/payment")
@RequiredArgsConstructor
@Tag(name = "Payment Management Endpoints", description = "Stripe-backed payment endpoints for course checkout")
@SecurityRequirement(name = "bearerAuth")
public class PaymentController {

		private final PaymentService paymentService;
		
		@Operation(
				summary     = "Initiate checkout",
				description = "Creates a Stripe Checkout Session for the student's cart. "
						              + "The response contains a `checkoutUrl` — redirect the browser there "
						              + "to complete payment on Stripe's hosted page."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "Stripe session created",
						content = @Content(schema = @Schema(implementation = PaymentResponse.class))),
				@ApiResponse(responseCode = "400", description = "Empty cart or amount mismatch"),
				@ApiResponse(responseCode = "401", description = "Unauthenticated"),
				@ApiResponse(responseCode = "404", description = "Cart not found"),
				@ApiResponse(responseCode = "502", description = "Stripe API error")
		})
		@PostMapping("/checkout")
		@PreAuthorize("hasRole('STUDENT')")
		public ResponseEntity<PaymentResponse> processPayment(
				@Valid @RequestBody PaymentRequest request)  {
			
			return ResponseEntity
					       .status(HttpStatus.CREATED)
					       .body(paymentService.processPayment(request));
		}
		
		@Operation(
				summary     = "Get payment history",
				description = "Returns a paginated list of all payments for the authenticated student, "
						              + "sorted newest-first. Supports standard Spring Pageable params: "
						              + "`page`, `size`, `sort`."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Payment history returned"),
				@ApiResponse(responseCode = "401", description = "Unauthenticated")
		})
		@GetMapping("/history")
		@PreAuthorize("hasRole('STUDENT')")
		public ResponseEntity<Page<PaymentResponse>> fetchPaymentHistories(
				@PageableDefault(size = 10, sort = "createdAt") Pageable pageable) {
			
			return ResponseEntity.ok()
					       .cacheControl ( CacheControl.maxAge ( 1, TimeUnit.MINUTES ).cachePublic () )
					       .body ( paymentService.fetchPaymentHistories(pageable) );
		}
		
		@Operation(
				summary     = "Get a single payment",
				description = "Returns one payment record by its internal UUID. "
						              + "Students can only access their own payments."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Payment found",
						content = @Content(schema = @Schema(implementation = PaymentResponse.class))),
				@ApiResponse(responseCode = "401", description = "Unauthenticated"),
				@ApiResponse(responseCode = "403", description = "Payment does not belong to your account"),
				@ApiResponse(responseCode = "404", description = "Payment not found")
		})
		@GetMapping("/history/{id}")
		@PreAuthorize("hasRole('STUDENT')")
		public ResponseEntity<PaymentResponse> fetchPaymentHistory(
				@Parameter(description = "Internal payment UUID", required = true)
				@PathVariable UUID id) {
			
			return ResponseEntity.ok()
					       .cacheControl (CacheControl.maxAge ( 1, TimeUnit.MINUTES ).cachePublic () )
					       .body ( paymentService.fetchPaymentHistory(id) );
		}
		
		@Operation(
				summary     = "Delete a payment record",
				description = "Deletes a CANCELLED or FAILED payment record. "
						              + "SUCCEEDED payments cannot be deleted as they are financial audit records."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "204", description = "Payment record deleted"),
				@ApiResponse(responseCode = "400", description = "Cannot delete a SUCCEEDED payment"),
				@ApiResponse(responseCode = "401", description = "Unauthenticated"),
				@ApiResponse(responseCode = "403", description = "Payment does not belong to your account"),
				@ApiResponse(responseCode = "404", description = "Payment not found")
		})
		@DeleteMapping("/history/{id}")
		@PreAuthorize("hasRole('STUDENT')")
		public ResponseEntity<Void> deletePaymentHistory(
				@Parameter(description = "Internal payment UUID", required = true)
				@PathVariable UUID id) {
			
			paymentService.deletePaymentHistory(id);
			return ResponseEntity.noContent().build();
		}
		
		@Operation(
				summary     = "Refund a payment",
				description = "Issues a full refund via Stripe for a SUCCEEDED payment. "
						              + "The payment status is updated to REFUNDED."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Payment refunded",
						content = @Content(schema = @Schema(implementation = PaymentResponse.class))),
				@ApiResponse(responseCode = "400", description = "Payment is not in SUCCEEDED state"),
				@ApiResponse(responseCode = "401", description = "Unauthenticated"),
				@ApiResponse(responseCode = "403", description = "Payment does not belong to your account"),
				@ApiResponse(responseCode = "404", description = "Payment not found"),
				@ApiResponse(responseCode = "502", description = "Stripe refund API error")
		})
		@PostMapping("/{id}/refund")
		@PreAuthorize("hasRole('STUDENT')")
		public ResponseEntity<PaymentResponse> refundPayment(
				@Parameter(description = "Internal payment UUID", required = true)
				@PathVariable UUID id) {
			
			return ResponseEntity.ok(paymentService.refundPayment(id));
		}
		
		@Operation(
				summary     = "Cancel a payment",
				description = "Cancels a PENDING payment and its associated Stripe PaymentIntent. "
						              + "The payment status is updated to CANCELLED."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Payment cancelled",
						content = @Content(schema = @Schema(implementation = PaymentResponse.class))),
				@ApiResponse(responseCode = "400", description = "Payment is not in PENDING state"),
				@ApiResponse(responseCode = "401", description = "Unauthenticated"),
				@ApiResponse(responseCode = "403", description = "Payment does not belong to your account"),
				@ApiResponse(responseCode = "404", description = "Payment not found"),
				@ApiResponse(responseCode = "502", description = "Stripe cancel API error")
		})
		@PostMapping("/{id}/cancel")
		@PreAuthorize("hasRole('STUDENT')")
		public ResponseEntity<PaymentResponse> cancelPayment(
				@Parameter(description = "Internal payment UUID", required = true)
				@PathVariable UUID id) {
			
			return ResponseEntity.ok(paymentService.cancelPayment(id));
		}
}