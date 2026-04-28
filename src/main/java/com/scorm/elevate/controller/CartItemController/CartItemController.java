package com.scorm.elevate.controller.CartItemController;

import com.scorm.elevate.dtos.cart.CartItemRequest;
import com.scorm.elevate.dtos.cart.ShoppingCartResponse;
import com.scorm.elevate.service.shoppingCart.ShoppingCartService;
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
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/${api.version}/cart")
@RequiredArgsConstructor
@Tag(name = "Shopping Cart Management Endpoints", description = "Endpoints for managing a student's shopping cart")
@SecurityRequirement(name = "bearerAuth")
public class CartItemController {

		private final ShoppingCartService shoppingCartService;
		
		@Operation(
				summary     = "Add a course to cart",
				description = "Adds a course to the authenticated student's cart. "
						              + "Silently skips if the course is already present."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "Course added — updated cart returned",
						content = @Content(schema = @Schema(implementation = ShoppingCartResponse.class))),
				@ApiResponse(responseCode = "400", description = "Invalid request body"),
				@ApiResponse(responseCode = "401", description = "Unauthenticated"),
				@ApiResponse(responseCode = "404", description = "Course not found")
		})
		@PostMapping("/items")
		@PreAuthorize("hasRole('STUDENT')")
		@ResponseStatus(HttpStatus.CREATED)
		public ResponseEntity<ShoppingCartResponse> addCourseToCart(
				@Valid @RequestBody CartItemRequest request) {
			
			return ResponseEntity
					       .status(HttpStatus.CREATED)
					       .body(shoppingCartService.addCourseToCart(request));
		}
		
		@Operation(
				summary     = "Get full cart",
				description = "Returns all items in the authenticated student's cart "
						              + "including course details and total price."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Cart returned successfully",
						content = @Content(schema = @Schema(implementation = ShoppingCartResponse.class))),
				@ApiResponse(responseCode = "401", description = "Unauthenticated")
		})
		@GetMapping
		@PreAuthorize("hasRole('STUDENT')")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<ShoppingCartResponse> fetchCartItems() {
			return ResponseEntity.ok().cacheControl (
					CacheControl.maxAge ( 1, TimeUnit.SECONDS ).cachePublic ()
			).body ( shoppingCartService.fetchCartItems() );
		}
		
		@Operation(
				summary     = "Get a single cart item",
				description = "Returns the cart scoped to a specific item. "
						              + "Throws 403 if the item does not belong to the student."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Cart item found",
						content = @Content(schema = @Schema(implementation = ShoppingCartResponse.class))),
				@ApiResponse(responseCode = "401", description = "Unauthenticated"),
				@ApiResponse(responseCode = "403", description = "Item does not belong to your cart"),
				@ApiResponse(responseCode = "404", description = "Cart item not found")
		})
		@GetMapping("/items/{itemId}")
		@PreAuthorize("hasRole('STUDENT')")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<ShoppingCartResponse> fetchCartItem(
				@Parameter(description = "UUID of the cart item", required = true)
				@PathVariable UUID itemId) {
			
			return ResponseEntity.ok()
					       .cacheControl (CacheControl.maxAge ( 1, TimeUnit.MINUTES ).cachePublic ()  )
					       .body ( shoppingCartService.fetchCartItem(itemId) );
		}
		
		
		@Operation(
				summary     = "Remove a course from cart",
				description = "Removes a specific course from the student's cart. "
						              + "Returns the updated cart after removal."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Item removed — updated cart returned",
						content = @Content(schema = @Schema(implementation = ShoppingCartResponse.class))),
				@ApiResponse(responseCode = "401", description = "Unauthenticated"),
				@ApiResponse(responseCode = "403", description = "Item does not belong to your cart"),
				@ApiResponse(responseCode = "404", description = "Cart item not found")
		})
		@DeleteMapping("/items/{itemId}")
		@PreAuthorize("hasRole('STUDENT')")
		public ResponseEntity<ShoppingCartResponse> deleteCartItem(
				@Parameter(description = "UUID of the cart item to remove", required = true)
				@PathVariable UUID itemId) {
			
			return ResponseEntity.ok(shoppingCartService.deleteCartItem(itemId));
		}
		
		@Operation(
				summary     = "Count cart items",
				description = "Returns the total number of courses in the "
						              + "authenticated student's cart without loading full item data."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Count returned"),
				@ApiResponse(responseCode = "401", description = "Unauthenticated")
		})
		@GetMapping("/count")
		@PreAuthorize("hasRole('STUDENT')")
		public ResponseEntity<Map<String, Long>> countCartItems() {
			long count = shoppingCartService.countTotalNumberOfCartItems();
			return ResponseEntity.ok(Map.of("totalItems", count));
		}
}