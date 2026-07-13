package com.scorm.elevate.controller.courseAssignmentController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.assignment.UpdateAssignmentAccessRequestDto;
import com.scorm.elevate.dtos.courseAssignment.AssignCourseRequestDto;
import com.scorm.elevate.dtos.courseAssignment.CourseAssignmentResponseDto;
import com.scorm.elevate.dtos.courseAssignment.UpdateCourseAssignmentProgressRequestDto;
import com.scorm.elevate.service.courseAssignmentService.CourseAssignmentService;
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
@RequestMapping("/api/${api.version}/course-assignments")
public class CourseAssignmentController {

	private final CourseAssignmentService courseAssignmentService;

	@PostMapping
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	public ResponseEntity<CustomSuccessResponseMessage<List<CourseAssignmentResponseDto>>> assignCourse(
			@Valid @RequestBody AssignCourseRequestDto request
	) {
		List<CourseAssignmentResponseDto> data = courseAssignmentService.assignCourse(request);
		return ResponseEntity.status(HttpStatus.CREATED).body(
				new CustomSuccessResponseMessage<>("Course assigned successfully", HttpStatus.CREATED.value(), data)
		);
	}

	@GetMapping("/me")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<List<CourseAssignmentResponseDto>>> myAssignments() {
		List<CourseAssignmentResponseDto> data = courseAssignmentService.listAssignmentsForCurrentUser();
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("Assignments fetched successfully", HttpStatus.OK.value(), data));
	}

	@GetMapping
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	public ResponseEntity<CustomSuccessResponseMessage<List<CourseAssignmentResponseDto>>> allAssignments() {
		List<CourseAssignmentResponseDto> data = courseAssignmentService.listAllAssignments();
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("Assignments fetched successfully", HttpStatus.OK.value(), data));
	}

	@GetMapping("/learner/{learnerId}")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	public ResponseEntity<CustomSuccessResponseMessage<List<CourseAssignmentResponseDto>>> assignmentsForLearner(
			@PathVariable UUID learnerId
	) {
		List<CourseAssignmentResponseDto> data = courseAssignmentService.listAssignmentsForLearner(learnerId);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("Assignments fetched successfully", HttpStatus.OK.value(), data));
	}

	@PatchMapping("/{assignmentId}/progress")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<CourseAssignmentResponseDto>> updateProgress(
			@PathVariable UUID assignmentId,
			@Valid @RequestBody UpdateCourseAssignmentProgressRequestDto request
	) {
		CourseAssignmentResponseDto data = courseAssignmentService.updateProgress(assignmentId, request);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("Assignment progress updated successfully", HttpStatus.OK.value(), data));
	}

	@PatchMapping("/{assignmentId}/access")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	public ResponseEntity<CustomSuccessResponseMessage<CourseAssignmentResponseDto>> updateAccess(
			@PathVariable UUID assignmentId,
			@Valid @RequestBody UpdateAssignmentAccessRequestDto request
	) {
		CourseAssignmentResponseDto data = courseAssignmentService.updateAccess(assignmentId, request);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("Assignment access updated successfully", HttpStatus.OK.value(), data));
	}
}
