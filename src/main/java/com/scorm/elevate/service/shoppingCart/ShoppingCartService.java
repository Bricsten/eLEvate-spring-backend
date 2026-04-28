package com.scorm.elevate.service.shoppingCart;
import com.scorm.elevate.dtos.cart.CartItemRequest;
import com.scorm.elevate.dtos.cart.ShoppingCartResponse;
import com.scorm.elevate.entity.CartItem.CartItem;
import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.shoppingCart.ShoppingCart;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.exception.unAuthorizedException.UnAuthorizedException;
import com.scorm.elevate.mappers.cartMapper.CartItemMapper;
import com.scorm.elevate.mappers.cartMapper.ShoppingCartMapper;
import com.scorm.elevate.repository.cartRepository.CartItemRepository;
import com.scorm.elevate.repository.cartRepository.ShoppingCartRepository;
import com.scorm.elevate.repository.courseRepository.CourseRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional
@Slf4j
@RequiredArgsConstructor
public class ShoppingCartService {
		
		private final ShoppingCartRepository shoppingCartRepository;
		private final CartItemRepository cartItemRepository;
		private final UserRepository userRepository;
		private final CourseRepository courseRepository;
		private final ShoppingCartMapper shoppingCartMapper;
		private final CartItemMapper cartItemMapper;
		
		private User currentStudent() {
			String email = SecurityContextHolder.getContext()
					               .getAuthentication().getName();
			return userRepository.findByEmail(email)
					       .orElseThrow(() -> new NotFoundException (
							       "Authenticated user not found: " + email));
		}
		
		private ShoppingCart getOrCreateCart( User student) {
			return shoppingCartRepository.findByStudent_Id(student.getId())
					       .orElseGet(() -> {
						       log.info("Creating new cart for student [{}]", student.getId());
						       ShoppingCart cart = ShoppingCart.builder()
								                           .student(student)
								                           .build();
						       return shoppingCartRepository.save(cart);
					       });
		}
		
		public ShoppingCartResponse addCourseToCart( CartItemRequest request) {
			User student = currentStudent();
			log.info("Student [{}] adding course [{}] to cart", student.getId(), request.courseId());
			
			Course course = courseRepository.findById(request.courseId())
					                .orElseThrow(() -> new NotFoundException(
							                "Course not found: " + request.courseId()));
			
			ShoppingCart cart = getOrCreateCart(student);
			
			boolean alreadyInCart = cartItemRepository
					                        .existsByCart_IdAndCourse_Id(cart.getId(), course.getId());
			
			if (alreadyInCart) {
				log.info("Course [{}] already in cart [{}] — skipping duplicate add",
						course.getId(), cart.getId());
				return shoppingCartMapper.toResponse(
						shoppingCartRepository.findByStudentIdWithItems(student.getId())
								.orElse(cart));
			}
			
			CartItem item = CartItem.builder()
					                .cart(cart)
					                .course(course)
					                .priceSnapshot(course.getPrice())
					                .build();
			
			cartItemRepository.save(item);
			cart.getItems().add(item);
			
			log.info("Course [{}] added to cart [{}]", course.getId(), cart.getId());
			
			ShoppingCart updated = shoppingCartRepository
					                       .findByStudentIdWithItems(student.getId())
					                       .orElse(cart);
			
			return shoppingCartMapper.toResponse(updated);
		}
		
		@Transactional(readOnly = true)
		public ShoppingCartResponse fetchCartItems() {
			User student = currentStudent();
			log.info("Fetching cart for student [{}]", student.getId());
			
			ShoppingCart cart = shoppingCartRepository
					                    .findByStudentIdWithItems(student.getId())
					                    .orElseGet(() -> getOrCreateCart(student));
			
			return shoppingCartMapper.toResponse(cart);
		}
		
		@Transactional(readOnly = true)
		public ShoppingCartResponse fetchCartItem(UUID cartItemId) {
			User student = currentStudent();
			log.info("Student [{}] fetching cart item [{}]", student.getId(), cartItemId);
			
			ShoppingCart cart = shoppingCartRepository
					                    .findByStudent_Id(student.getId())
					                    .orElseThrow(() -> new NotFoundException("Cart not found for student"));
			
			CartItem item = cartItemRepository.findById(cartItemId)
					                .orElseThrow(() -> new NotFoundException (
							                "Cart item not found: " + cartItemId));
			
			if (!item.getCart().getId().equals(cart.getId())) {
				throw new UnAuthorizedException (
						"Cart item [" + cartItemId + "] does not belong to your cart");
			}
			
			ShoppingCart fullCart = shoppingCartRepository
					                        .findByStudentIdWithItems(student.getId())
					                        .orElse(cart);
			
			return shoppingCartMapper.toResponse(fullCart);
		}
		
		public ShoppingCartResponse deleteCartItem(UUID cartItemId) {
			User student = currentStudent();
			log.info("Student [{}] removing cart item [{}]", student.getId(), cartItemId);
			
			ShoppingCart cart = shoppingCartRepository
					                    .findByStudent_Id(student.getId())
					                    .orElseThrow(() -> new NotFoundException ("Cart not found for student"));
			
			CartItem item = cartItemRepository.findById(cartItemId)
					                .orElseThrow(() -> new NotFoundException(
							                "Cart item not found: " + cartItemId));
			
			if (!item.getCart().getId().equals(cart.getId())) {
				throw new UnAuthorizedException (
						"Cart item [" + cartItemId + "] does not belong to your cart");
			}
			
			cartItemRepository.deleteByCart_IdAndCourse_Id(
					cart.getId(), item.getCourse().getId());
			
			log.info("Cart item [{}] removed from cart [{}]", cartItemId, cart.getId());
			
			ShoppingCart updated = shoppingCartRepository
					                       .findByStudentIdWithItems(student.getId())
					                       .orElse(cart);
			
			return shoppingCartMapper.toResponse(updated);
		}

		@Transactional(readOnly = true)
		public long countTotalNumberOfCartItems() {
			User student = currentStudent();
			log.info("Counting cart items for student [{}]", student.getId());
			
			return shoppingCartRepository
					       .findByStudent_Id(student.getId())
					       .map(cart -> cartItemRepository.countByCart_Id(cart.getId()))
					       .orElse(0L);
		}
}