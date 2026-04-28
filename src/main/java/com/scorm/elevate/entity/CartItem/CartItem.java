package com.scorm.elevate.entity.CartItem;

import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.shoppingCart.ShoppingCart;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "cart_items",
		uniqueConstraints = @UniqueConstraint(columnNames = {"cart_id", "course_id"}))
public class CartItem {

		@Id
		@GeneratedValue(strategy = GenerationType.UUID)
		@Column(updatable = false, nullable = false)
		private UUID id;
		
		@ManyToOne(fetch = FetchType.LAZY, optional = false)
		@JoinColumn(name = "cart_id", nullable = false)
		private ShoppingCart cart;
		
		@ManyToOne(fetch = FetchType.LAZY, optional = false)
		@JoinColumn(name = "course_id", nullable = false)
		private Course course;
		
		/**
		 * Snapshot of the course price at the time it was added to the cart.
		 * Protects against price changes between add-to-cart and checkout.
		 */
		@Column(nullable = false, precision = 10, scale = 2)
		private BigDecimal priceSnapshot;
}