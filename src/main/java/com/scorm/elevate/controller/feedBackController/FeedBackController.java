package com.scorm.elevate.controller.feedBackController;

import com.scorm.elevate.dtos.feedback.FeedBackRequestDTO;
import com.scorm.elevate.dtos.feedback.FeedBackResponseDTO;
import com.scorm.elevate.service.feedBackService.FeedBackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/${api.version}/feedback")
@RequiredArgsConstructor
@Tag(
		name = "FeedBack Management Endpoints",
		description = "Endpoints for managing user feedbacks"
)
public class FeedBackController {

		private final FeedBackService feedBackService;
		
		@PostMapping
		@Operation(
				summary = "Submit Feedback",
				description = "Creates and submits a new feedback"
		)
		public ResponseEntity<FeedBackResponseDTO> submitFeedback(
				@Valid @RequestBody FeedBackRequestDTO requestDTO
		) {
			
			FeedBackResponseDTO response =
					feedBackService.submitFeedback(requestDTO);
			
			return ResponseEntity
					       .status(HttpStatus.CREATED)
					       .body(response);
		}
		
		/**
		 * Fetch All Feedbacks
		 */
		@GetMapping
		@Operation(
				summary = "Fetch All Feedbacks",
				description = "Retrieves all feedback records"
		)
		public ResponseEntity<List<FeedBackResponseDTO>> fetchAllFeedbacks() {
			
			return ResponseEntity.ok()
					       .cacheControl(CacheControl.maxAge ( 5, TimeUnit.MINUTES).cachePublic ())
					       .body ( 	feedBackService.fetchAllFeedbacks() );
		}
		
		@GetMapping("/{id}")
		@Operation(
				summary = "Fetch Feedback By ID",
				description = "Retrieves a single feedback using its ID"
		)
		public ResponseEntity<FeedBackResponseDTO> fetchFeedbackById(
				@PathVariable UUID id
		) {
			
			return ResponseEntity.ok()
					       .cacheControl ( CacheControl.maxAge ( 5, TimeUnit.MINUTES).cachePublic () )
					       .body ( 	feedBackService.fetchFeedbackById(id) );
		}
		
		@PutMapping("/{id}")
		@Operation(
				summary = "Update Feedback",
				description = "Updates an existing feedback record"
		)
		public ResponseEntity<FeedBackResponseDTO> updateFeedback(
				@PathVariable UUID id,
				@Valid @RequestBody FeedBackRequestDTO requestDTO
		) {
			
			return ResponseEntity.ok(
					feedBackService.updateFeedback(id, requestDTO)
			);
		}
		
		/**
		 * Delete Feedback
		 */
		@DeleteMapping("/{id}")
		@Operation(
				summary = "Delete Feedback",
				description = "Deletes a feedback using its ID"
		)
		public ResponseEntity<String> deleteFeedback(
				@PathVariable UUID id
		) {
			
			feedBackService.deleteFeedback(id);
			
			return ResponseEntity.ok("Feedback deleted successfully");
		}
		
		@GetMapping("/count")
		@Operation(
				summary = "Count All Feedbacks",
				description = "Returns the total number of feedbacks"
		)
		public ResponseEntity<Long> countAllFeedbacks() {
			
			return ResponseEntity.ok()
					       .cacheControl (
								   CacheControl.maxAge ( 5, TimeUnit.MINUTES ).cachePublic ()
					       )
					       .body ( feedBackService.countAllFeedbacks() );
		}

		@Operation(
				summary = "Mark a report dealt with",
				description = "Deleting was the only action available, which loses the report and tells nobody anything."
		)
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@PatchMapping("/{id}/resolve")
		public ResponseEntity<com.scorm.elevate.dtos.feedback.FeedBackResponseDTO> resolve(
				@PathVariable UUID id,
				@RequestBody(required = false) java.util.Map<String, String> body
		) {
			String resolution = body == null ? null : body.get("resolution");
			return ResponseEntity.ok(feedBackService.resolveFeedback(id, resolution));
		}

		@Operation(summary = "Put a report back in the queue")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@PatchMapping("/{id}/reopen")
		public ResponseEntity<com.scorm.elevate.dtos.feedback.FeedBackResponseDTO> reopen(@PathVariable UUID id) {
			return ResponseEntity.ok(feedBackService.reopenFeedback(id));
		}
}