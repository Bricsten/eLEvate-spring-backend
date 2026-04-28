package com.scorm.elevate.entity.shoppingCart;

import com.scorm.elevate.entity.CartItem.CartItem;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.user.User;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity(name = "ShoppingCart")
@Table(
		name = "shopping_carts",
		uniqueConstraints = @UniqueConstraint(
				name = "uq_shopping_carts_student",
				columnNames = "student_id"
		)
)
public class ShoppingCart {

		@Id
		@GeneratedValue(strategy = GenerationType.UUID)
		@Column(updatable = false, nullable = false)
		private UUID id;

		@OneToOne(fetch = FetchType.LAZY, optional = false)
		@JoinColumn(name = "user_id", nullable = false, unique = true)
		private User student;
		
		@OneToMany(
				mappedBy = "cart",
				cascade = CascadeType.ALL,
				orphanRemoval = true,
				fetch = FetchType.LAZY
		)
		@Builder.Default
		private List< CartItem > items = new ArrayList<>();
		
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
		
		public void addCourse( Course course) {
			boolean alreadyInCart = items.stream()
					                        .anyMatch(item -> item.getCourse().getId().equals(course.getId()));
			if (alreadyInCart) return;
			
			CartItem item = CartItem.builder()
					                .cart(this)
					                .course(course)
					                .priceSnapshot(course.getPrice())
					                .build();
			items.add(item);
		}
		
		public void removeCourse(UUID courseId) {
			items.removeIf(item -> item.getCourse().getId().equals(courseId));
		}
		
		public BigDecimal getTotalPrice() {
			return items.stream()
					       .map(CartItem::getPriceSnapshot)
					       .reduce(BigDecimal.ZERO, BigDecimal::add);
		}
		
}