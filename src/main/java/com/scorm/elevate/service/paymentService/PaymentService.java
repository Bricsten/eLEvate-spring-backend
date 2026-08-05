package com.scorm.elevate.service.paymentService;

import com.scorm.elevate.dtos.payment.PaymentRequest;
import com.scorm.elevate.dtos.payment.PaymentResponse;
import com.scorm.elevate.entity.payment.Payment;
import com.scorm.elevate.entity.shoppingCart.ShoppingCart;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.PaymentStatus;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.globalStripeException.GlobalStripeException;
import com.scorm.elevate.exception.internalServerErrorException.InternalServerErrorException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.exception.paymentProcessingException.PaymentProcessingException;
import com.scorm.elevate.exception.unAuthorizedException.UnAuthorizedException;
import com.scorm.elevate.mappers.paymentMapper.PaymentMapper;
import com.scorm.elevate.repository.cartRepository.CartItemRepository;
import com.scorm.elevate.repository.cartRepository.ShoppingCartRepository;
import com.scorm.elevate.repository.paymentRepository.PaymentRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.stripe.Stripe;
import com.stripe.exception.StripeException;
import com.stripe.model.PaymentIntent;
import com.stripe.model.Refund;
import com.stripe.model.checkout.Session;
import com.stripe.net.RequestOptions;
import com.stripe.param.PaymentIntentCancelParams;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.checkout.SessionCreateParams;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional
@RequiredArgsConstructor
@Slf4j
public class PaymentService {
			
			private final PaymentRepository paymentRepository;
			private final ShoppingCartRepository shoppingCartRepository;
			private final UserRepository userRepository;
			private final CartItemRepository cartItemRepository;
			private final PaymentMapper paymentMapper;
			
			@Value("${stripe.api-key}")
			private String stripeSecretKey;
			
			private User currentStudent() {
				String email = SecurityContextHolder.getContext()
						               .getAuthentication().getName();
				return userRepository.findByEmail(email)
						       .orElseThrow(() -> new NotFoundException (
								       "Authenticated user not found: " + email));
			}
			
			private long toCents(BigDecimal amount) {
				return amount.multiply(BigDecimal.valueOf(100)).longValue();
			}

			@Transactional
			public PaymentResponse processPayment(PaymentRequest paymentRequest)  {

				User student = currentStudent();
				log.info("Processing payment for student [{}], cart [{}]",
						student.getId(), paymentRequest.cartId());

				ShoppingCart cart = shoppingCartRepository
						.findByIdWithItems(paymentRequest.cartId())
						.orElseThrow(() -> new NotFoundException(
								"Cart not found: " + paymentRequest.cartId()));

				if (!cart.getStudent().getId().equals(student.getId())) {
					throw new UnAuthorizedException(
							"Cart [" + paymentRequest.cartId() + "] does not belong to your account");
				}

				if (cart.getItems().isEmpty()) {
					throw new BadRequestException("Cannot checkout an empty cart");
				}

				try {
					Optional<Payment> existing = paymentRepository.findByCartIdAndStatus(
							cart.getId(),
							PaymentStatus.PENDING);

					RequestOptions options = RequestOptions.builder()
							.setApiKey(stripeSecretKey)
							.build();

					if (existing.isPresent()) {
						Session session = Session.retrieve(
								existing.get().getStripeSessionId(), options);

						return paymentMapper.enrichWithCheckoutUrl(
								paymentMapper.toResponse(existing.get()),
								session.getUrl()
						);
					}
				} catch (StripeException ex) {
					throw new GlobalStripeException("Stripe processing failed for cart: "
							+ paymentRequest.cartId(), ex);
				}

				boolean alreadyPurchased = paymentRepository.existsSuccessfulPayment(cart.getId());
				if (alreadyPurchased) {
					throw new BadRequestException("This cart has already been paid.");
				}

				BigDecimal serverTotal = cartItemRepository
						.sumPriceSnapshotByCartId(cart.getId());

				if (serverTotal.compareTo(paymentRequest.amount()) != 0) {
					throw new BadRequestException(
							"Amount mismatch: client sent " + paymentRequest.amount()
									+ " but server computed " + serverTotal);
				}

				try {
					List<SessionCreateParams.LineItem> lineItems = cart.getItems().stream()
							.map(item -> SessionCreateParams.LineItem.builder()
									.setQuantity(1L)
									.setPriceData(SessionCreateParams.LineItem.PriceData.builder()
											.setCurrency(paymentRequest.currency().name().toLowerCase())
											.setUnitAmount(toCents(item.getPriceSnapshot()))
											.setProductData(
													SessionCreateParams.LineItem.PriceData.ProductData
															.builder()
															.setName(item.getCourse().getTitle())
															.addImage(item.getCourse().getThumbnail())
															.build())
											.build())
									.build())
							.toList();

					SessionCreateParams params = SessionCreateParams.builder()
							.setMode(SessionCreateParams.Mode.PAYMENT)
							.setSuccessUrl(paymentRequest.successUrl())
							.setCancelUrl(paymentRequest.cancelUrl())
							.setCustomerEmail(student.getEmail())
							.addAllLineItem(lineItems)
							.build();

					RequestOptions options = RequestOptions.builder()
							.setApiKey(stripeSecretKey)
							.setIdempotencyKey(cart.getId().toString())
							.build();

					Session session = Session.create(params, options);

					Payment payment = paymentMapper.toEntity(paymentRequest);
					payment.setStudent(student);
					payment.setCart(cart);
					payment.setStripeSessionId(session.getId());
					payment.setStripePaymentIntentId(session.getPaymentIntent());
					payment.setStatus(PaymentStatus.PENDING);
					payment.setAmount(serverTotal);

					Payment saved = paymentRepository.save(payment);
					log.info("Payment [{}] created with Stripe session [{}]",
							saved.getId(), session.getId());

					PaymentResponse response = paymentMapper.toResponse(saved);
					return paymentMapper.enrichWithCheckoutUrl(response, session.getUrl());

				} catch (StripeException ex) {
					log.error("Stripe session creation failed for student [{}]: {}",
							student.getId(), ex.getMessage(), ex);
					throw new PaymentProcessingException(
							"Failed to create Stripe checkout session: " + ex.getMessage());
				}
			}

			@Transactional(readOnly = true)
			public Page<PaymentResponse> fetchPaymentHistories(Pageable pageable) {
				User student = currentStudent();
				log.info("Fetching payment histories for student [{}]", student.getId());
				
				return paymentRepository
						       .findByStudent_IdOrderByCreatedAtDesc(student.getId(), pageable)
						       .map(paymentMapper::toResponse);
			}
			
			@Transactional(readOnly = true)
			public PaymentResponse fetchPaymentHistory(UUID id) {
				User student = currentStudent();
				log.info("Student [{}] fetching payment [{}]", student.getId(), id);
				
				Payment payment = paymentRepository.findById(id)
						                  .orElseThrow(() -> new NotFoundException(
								                  "Payment not found: " + id));
				
				if (!payment.getStudent().getId().equals(student.getId())) {
					throw new UnAuthorizedException(
							"Payment [" + id + "] does not belong to your account");
				}
				
				return paymentMapper.toResponse(payment);
			}
			
			public void deletePaymentHistory(UUID id) {
				User student = currentStudent();
				log.info("Student [{}] deleting payment record [{}]", student.getId(), id);
				
				Payment payment = paymentRepository.findById(id)
						                  .orElseThrow(() -> new NotFoundException(
								                  "Payment not found: " + id));
				
				if (!payment.getStudent().getId().equals(student.getId())) {
					throw new UnAuthorizedException (
							"Payment [" + id + "] does not belong to your account");
				}
				
				if (payment.getStatus() == PaymentStatus.SUCCEEDED) {
					throw new BadRequestException (
							"Cannot delete a succeeded payment — it is a financial record");
				}
				
				paymentRepository.delete(payment);
				log.info("Payment record [{}] deleted", id);
			}

			public PaymentResponse refundPayment(UUID id) {
				Stripe.apiKey = stripeSecretKey;

				User student = currentStudent();
				log.info("Student [{}] requesting refund for payment [{}]", student.getId(), id);


				Payment payment = paymentRepository.findByIdForUpdate(id)
						.orElseThrow(() -> new NotFoundException("Payment not found: " + id));

				if (!payment.getStudent().getId().equals(student.getId())) {
					throw new UnAuthorizedException(
							"Payment [" + id + "] does not belong to your account");
				}

				if (payment.getStatus() == PaymentStatus.REFUNDED) {
					throw new BadRequestException("Payment has already been refunded.");
				}

				if (payment.getStatus() != PaymentStatus.SUCCEEDED) {
					throw new BadRequestException(
							"Only SUCCEEDED payments can be refunded. Current status: "
									+ payment.getStatus());
				}

				try {
					RefundCreateParams params = RefundCreateParams.builder()
							.setPaymentIntent(payment.getStripePaymentIntentId())
							.build();

					RequestOptions options = RequestOptions.builder()
							.setIdempotencyKey("refund-" + id.toString())
							.build();

					Refund refund = Refund.create(params, options);
					payment.setStatus(PaymentStatus.REFUNDED);
					Payment saved = paymentRepository.save(payment);
					log.info("Payment [{}] refunded via Stripe. Refund ID: {}", id, refund.getId());

					return paymentMapper.toResponse(saved);

				} catch (StripeException ex) {
					log.error("Stripe refund failed for payment [{}]", id, ex);
					throw new InternalServerErrorException(
							"Stripe refund failed: " + ex.getMessage());
				}
			}

			@Transactional
			public PaymentResponse cancelPayment(UUID id) {
				User student = currentStudent();
				log.info("Student [{}] cancelling payment [{}]", student.getId(), id);

				Payment payment = paymentRepository.findByIdForUpdate(id)
						.orElseThrow(() -> new NotFoundException("Payment not found: " + id));

				if (!payment.getStudent().getId().equals(student.getId())) {
					throw new UnAuthorizedException(
							"Payment [" + id + "] does not belong to your account");
				}

				if (payment.getStatus() == PaymentStatus.CANCELLED) {
					throw new BadRequestException(
							"Payment has already been cancelled. Status: " + payment.getStatus());
				}

				if (payment.getStatus() != PaymentStatus.PENDING) {
					throw new BadRequestException(
							"Only PENDING payments can be cancelled. Current status: "
									+ payment.getStatus());
				}

				try {
					if (payment.getStripePaymentIntentId() != null) {
						RequestOptions options = RequestOptions.builder()
								.setApiKey(stripeSecretKey)
								.setIdempotencyKey("cancel-" + id.toString())
								.build();

						PaymentIntent intent = PaymentIntent.retrieve(
								payment.getStripePaymentIntentId(), options);
						intent.cancel(PaymentIntentCancelParams.builder().build(), options);
					}

					payment.setStatus(PaymentStatus.CANCELLED);
					Payment saved = paymentRepository.save(payment);
					log.info("Payment [{}] cancelled", id);

					return paymentMapper.toResponse(saved);

				} catch (StripeException ex) {
					log.error("Stripe cancel failed for payment [{}]", id, ex);
					throw new InternalServerErrorException(
							"Stripe cancel failed: " + ex.getMessage());
				}
			}
}