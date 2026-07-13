package com.scorm.elevate.controller.scormAssignmentController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.assignment.UpdateAssignmentAccessRequestDto;
import com.scorm.elevate.dtos.scormAssignment.AssignScormRequestDto;
import com.scorm.elevate.dtos.scormAssignment.ScormAssignmentResponseDto;
import com.scorm.elevate.dtos.scormAssignment.UpdateScormAssignmentProgressRequestDto;
import com.scorm.elevate.service.scormAssignmentService.ScormAssignmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/${api.version}/scorm-assignments")
public class ScormAssignmentController {

	private final ScormAssignmentService scormAssignmentService;

	@PostMapping
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	public ResponseEntity<CustomSuccessResponseMessage<List<ScormAssignmentResponseDto>>> assignScorm(
			@Valid @RequestBody AssignScormRequestDto request
	) {
		List<ScormAssignmentResponseDto> data = scormAssignmentService.assignScorm(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(
				new CustomSuccessResponseMessage<>("SCORM package assigned successfully", HttpStatus.CREATED.value(), data)
		);
	}

	@GetMapping("/me")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<List<ScormAssignmentResponseDto>>> myAssignments() {
		List<ScormAssignmentResponseDto> data = scormAssignmentService.listAssignmentsForCurrentUser();
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM assignments fetched successfully", HttpStatus.OK.value(), data));
	}

	@GetMapping("/me/downloads")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<List<ScormAssignmentResponseDto>>> myDownloadableAssignments() {
		List<ScormAssignmentResponseDto> data = scormAssignmentService.listDownloadableAssignmentsForCurrentUser();
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("Downloadable SCORM assignments fetched successfully", HttpStatus.OK.value(), data));
	}

	@GetMapping
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	public ResponseEntity<CustomSuccessResponseMessage<List<ScormAssignmentResponseDto>>> allAssignments() {
		List<ScormAssignmentResponseDto> data = scormAssignmentService.listAllAssignments();
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM assignments fetched successfully", HttpStatus.OK.value(), data));
	}

	@GetMapping("/learner/{learnerId}")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	public ResponseEntity<CustomSuccessResponseMessage<List<ScormAssignmentResponseDto>>> assignmentsForLearner(
			@PathVariable UUID learnerId
	) {
		List<ScormAssignmentResponseDto> data = scormAssignmentService.listAssignmentsForLearner(learnerId);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM assignments fetched successfully", HttpStatus.OK.value(), data));
	}

	@PatchMapping("/{assignmentId}/progress")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<ScormAssignmentResponseDto>> updateProgress(
			@PathVariable UUID assignmentId,
			@Valid @RequestBody UpdateScormAssignmentProgressRequestDto request
	) {
		ScormAssignmentResponseDto data = scormAssignmentService.updateProgress(assignmentId, request);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM assignment progress updated successfully", HttpStatus.OK.value(), data));
	}

	@PatchMapping("/{assignmentId}/access")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	public ResponseEntity<CustomSuccessResponseMessage<ScormAssignmentResponseDto>> updateAccess(
			@PathVariable UUID assignmentId,
			@Valid @RequestBody UpdateAssignmentAccessRequestDto request
	) {
		ScormAssignmentResponseDto data = scormAssignmentService.updateAccess(assignmentId, request);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM assignment access updated successfully", HttpStatus.OK.value(), data));
	}
}
