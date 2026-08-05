package com.scorm.elevate.entity.payment;

import com.scorm.elevate.entity.shoppingCart.ShoppingCart;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.CurrencyType;
import com.scorm.elevate.enums.PaymentStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity(name = "Payment")
@Table(name = "payments")
public class Payment {

		@Id
		@GeneratedValue(strategy = GenerationType.UUID)
		@Column(updatable = false, nullable = false)
		private UUID id;
		
		@ManyToOne(fetch = FetchType.LAZY, optional = false)
		@JoinColumn(name = "user_id", nullable = false)
		private User student;
		
		@Column(name = "stripe_payment_intent_id", unique = true)
		private String stripePaymentIntentId;
		
		@Column(name = "stripe_session_id", unique = true)
		private String stripeSessionId;
		
		@Enumerated(EnumType.STRING)
		@Column(nullable = false)
		@Builder.Default
		private PaymentStatus status = PaymentStatus.PENDING;
		
		@Enumerated(EnumType.STRING)
		@Column(nullable = false)
		@Builder.Default
		private CurrencyType currency = CurrencyType.USD;
		
		@Column(nullable = false, precision = 10, scale = 2)
		private BigDecimal amount;

		@ManyToOne(fetch = FetchType.LAZY)
		@JoinColumn(name = "cart_id")
		private ShoppingCart cart;
		
		@Column(updatable = false, nullable = false)
		private Instant createdAt;
		
		@Column(nullable = false)
		private Instant updatedAt;
		
		@PrePersist
		protected void onCreate() {
			Instant now = Instant.now();
			this.createdAt = now;
			this.updatedAt = now;
		}
		
		@PreUpdate
		protected void onUpdate() {
			this.updatedAt = Instant.now();
		}
}