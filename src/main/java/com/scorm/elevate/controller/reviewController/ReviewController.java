package com.scorm.elevate.controller.reviewController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.review.CreateReviewRequestDto;
import com.scorm.elevate.dtos.review.CreateReviewResponseDto;
import com.scorm.elevate.service.reviewService.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/${api.version}/review")
@RequiredArgsConstructor
@Tag(name = "Review Management Endpoints", description = "Endpoints for creating, fetching, updating, deleting and searching reviews")
public class ReviewController {

		private final ReviewService reviewService;
		
		
		@Operation(
				summary     = "Create a review",
				description = "Creates a new review with an optional image uploaded to Cloudinary"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "Review created successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "400", description = "Validation error or bad request",   content = @Content),
				@ApiResponse(responseCode = "404", description = "Student not found",                 content = @Content),
				@ApiResponse(responseCode = "500", description = "Internal server error",             content = @Content)
		})
		@PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		@ResponseStatus(HttpStatus.CREATED)
		public ResponseEntity<CustomSuccessResponseMessage<CreateReviewResponseDto>> createReview(
				@Valid @RequestPart("data")
				CreateReviewRequestDto dto,
				
				@RequestPart(value = "image", required = false)
				@Parameter(description = "Optional review image (JPEG, PNG, WEBP, GIF — max 5MB)")
				MultipartFile image
		) {
			CreateReviewResponseDto data = reviewService.createReview(dto, image);
			return ResponseEntity.status(HttpStatus.CREATED).body(
					new CustomSuccessResponseMessage<>("Review created successfully", HttpStatus.CREATED.value(), data)
			);
		}
		
		@Operation(
				summary     = "Fetch all reviews",
				description = "Returns a paginated list of all reviews sorted by any field"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Reviews fetched successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "500", description = "Internal server error", content = @Content)
		})
		@GetMapping
		public ResponseEntity<CustomSuccessResponseMessage<Page<CreateReviewResponseDto>>> fetchReviews(
				@Parameter(description = "Page number (0-based)")  @RequestParam(defaultValue = "0")  int page,
				@Parameter(description = "Number of items per page") @RequestParam(defaultValue = "10") int size,
				@Parameter(description = "Field to sort by")       @RequestParam(defaultValue = "createdAt") String sortBy,
				@Parameter(description = "Sort direction: asc or desc") @RequestParam(defaultValue = "desc") String direction
		) {
			Sort sort     = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
			Pageable pageable = PageRequest.of(page, size, sort);
			Page<CreateReviewResponseDto> data = reviewService.fetchReviews(pageable);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Reviews fetched successfully", HttpStatus.OK.value(), data)
			);
		}
		
		@Operation(
				summary     = "Fetch a single review",
				description = "Returns a review by its UUID"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Review fetched successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "404", description = "Review not found", content = @Content),
				@ApiResponse(responseCode = "500", description = "Internal server error", content = @Content)
		})
		@GetMapping("/{id}")
		public ResponseEntity<CustomSuccessResponseMessage<CreateReviewResponseDto>> fetchReview(
				@Parameter(description = "UUID of the review") @PathVariable UUID id
		) {
			CreateReviewResponseDto data = reviewService.fetchReview(id);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Review fetched successfully", HttpStatus.OK.value(), data)
			);
		}
		
		@Operation(
				summary     = "Update a review",
				description = "Updates an existing review by UUID. Optionally replaces the image on Cloudinary"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Review updated successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "400", description = "Validation error",     content = @Content),
				@ApiResponse(responseCode = "404", description = "Review not found",     content = @Content),
				@ApiResponse(responseCode = "500", description = "Internal server error", content = @Content)
		})
		@PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<CreateReviewResponseDto>> updateReview(
				@Parameter(description = "UUID of the review to update") @PathVariable UUID id,
				
				@Valid @RequestPart("data") CreateReviewRequestDto dto,
				
				@RequestPart(value = "image", required = false)
				@Parameter(description = "Optional replacement image (JPEG, PNG, WEBP, GIF — max 5MB)")
				MultipartFile image
		) {
			CreateReviewResponseDto data = reviewService.updateReview(id, dto, image);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Review updated successfully", HttpStatus.OK.value(), data)
			);
		}
		
		@Operation(
				summary     = "Delete a review",
				description = "Deletes a review by UUID and removes its image from Cloudinary if present"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Review deleted successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "404", description = "Review not found",     content = @Content),
				@ApiResponse(responseCode = "500", description = "Internal server error", content = @Content)
		})
		@DeleteMapping("/{id}")
		public ResponseEntity<CustomSuccessResponseMessage<Void>> deleteReview(
				@Parameter(description = "UUID of the review to delete") @PathVariable UUID id
		) {
			reviewService.deleteReview(id);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Review deleted successfully", HttpStatus.OK.value(), null)
			);
		}
		
		@Operation(
				summary     = "Count total reviews",
				description = "Returns the total number of reviews in the system"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Review count fetched successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "500", description = "Internal server error", content = @Content)
		})
		@GetMapping("/count")
		public ResponseEntity<CustomSuccessResponseMessage<Long>> countTotalNumberOfReviews() {
			long count = reviewService.countTotalNumberOfReviews();
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Review count fetched successfully", HttpStatus.OK.value(), count)
			);
		}
		
		@Operation(
				summary     = "Search reviews",
				description = "Search reviews with filtering by studentId, rating range, keyword, date range, and image presence. Supports sorting and pagination"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Review search completed successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "400", description = "Invalid search parameters", content = @Content),
				@ApiResponse(responseCode = "500", description = "Internal server error",     content = @Content)
		})
		@GetMapping("/search")
		public ResponseEntity<CustomSuccessResponseMessage<Page<CreateReviewResponseDto>>> searchReviews(
				@Parameter(description = "Filter by student UUID")           @RequestParam(required = false) UUID    studentId,
				@Parameter(description = "Filter by exact rating (1–5)")     @RequestParam(required = false) Integer rating,
				@Parameter(description = "Filter by minimum rating (1–5)")   @RequestParam(required = false) Integer minRating,
				@Parameter(description = "Filter by maximum rating (1–5)")   @RequestParam(required = false) Integer maxRating,
				@Parameter(description = "Keyword search in description")    @RequestParam(required = false) String  keyword,
				@Parameter(description = "Filter reviews created after (ISO 8601)") @RequestParam(required = false)
				@DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)          Instant from,
				@Parameter(description = "Filter reviews created before (ISO 8601)") @RequestParam(required = false)
				@DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)          Instant to,
				@Parameter(description = "Filter by image presence: true = has image, false = no image") @RequestParam(required = false) Boolean hasImage,
				@Parameter(description = "Page number (0-based)")            @RequestParam(defaultValue = "0")          int     page,
				@Parameter(description = "Number of items per page")         @RequestParam(defaultValue = "10")         int     size,
				@Parameter(description = "Field to sort by")                 @RequestParam(defaultValue = "createdAt")  String  sortBy,
				@Parameter(description = "Sort direction: asc or desc")      @RequestParam(defaultValue = "desc")       String  direction
		) {
			Sort     sort     = direction.equalsIgnoreCase("asc") ? Sort.by(sortBy).ascending() : Sort.by(sortBy).descending();
			Pageable pageable = PageRequest.of(page, size, sort);
			
			Page<CreateReviewResponseDto> data = reviewService.searchReviews(
					studentId, rating, minRating, maxRating,
					keyword, from, to, hasImage, pageable
			);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Review search completed successfully", HttpStatus.OK.value(), data)
			);
		}
}