package com.scorm.elevate.controller.assignmentController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.assignment.*;
import com.scorm.elevate.service.assignmentService.AssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/${api.version}/assignments")
@RequiredArgsConstructor
@Tag(name = "Assignment Endpoints", description = "Admin creates assignments and sends them to learners; learners submit answers/files")
public class AssignmentController {

	private final AssignmentService assignmentService;

	@Operation(summary = "Upload an assignment/submission file")
	@PreAuthorize("isAuthenticated()")
	@PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<CustomSuccessResponseMessage<AssignmentUploadResponseDto>> upload(
			@RequestPart("file") MultipartFile file
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"File uploaded successfully", 200, assignmentService.uploadFile(file)));
	}

	// ── Admin ────────────────────────────────────────────────

	@Operation(summary = "Create and send an assignment to learners")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	@PostMapping
	public ResponseEntity<CustomSuccessResponseMessage<AssignmentResponseDto>> create(
			@Valid @RequestBody CreateAssignmentRequestDto request
	) {
		return ResponseEntity.status(201).body(new CustomSuccessResponseMessage<>(
				"Assignment created successfully", 201, assignmentService.createAssignment(request)));
	}

	@Operation(summary = "List all assignments (admin)")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	@GetMapping
	public ResponseEntity<CustomSuccessResponseMessage<List<AssignmentResponseDto>>> list() {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Assignments retrieved successfully", 200, assignmentService.listAssignments()));
	}

	@Operation(
			summary = "List a course's assignments in sequence order",
			description = "The assignments placed inside a course, ordered as the author arranged them."
	)
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	@GetMapping("/course/{courseId}")
	public ResponseEntity<CustomSuccessResponseMessage<List<AssignmentResponseDto>>> listForCourse(
			@PathVariable UUID courseId
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Course assignments retrieved successfully",
				200,
				assignmentService.listAssignmentsForCourse(courseId)));
	}

	@Operation(summary = "Reorder a course's assignments")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	@PatchMapping("/course/{courseId}/order")
	public ResponseEntity<CustomSuccessResponseMessage<List<AssignmentResponseDto>>> reorderForCourse(
			@PathVariable UUID courseId,
			@RequestBody List<UUID> orderedAssignmentIds
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Course assignments reordered successfully",
				200,
				assignmentService.reorderCourseAssignments(courseId, orderedAssignmentIds)));
	}

	@Operation(
			summary = "Count the learners enrolled on a course",
			description = "How many learners an assignment placed in this course would reach."
	)
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	@GetMapping("/course/{courseId}/cohort-size")
	public ResponseEntity<CustomSuccessResponseMessage<Integer>> courseCohortSize(
			@PathVariable UUID courseId
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Course cohort size retrieved successfully",
				200,
				assignmentService.countCourseCohort(courseId)));
	}

	@Operation(summary = "Get an assignment with its submissions (admin)")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	@GetMapping("/{id}")
	public ResponseEntity<CustomSuccessResponseMessage<AssignmentResponseDto>> get(@PathVariable UUID id) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Assignment retrieved successfully", 200, assignmentService.getAssignment(id)));
	}

	@Operation(summary = "Delete an assignment (admin)")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	@DeleteMapping("/{id}")
	public ResponseEntity<CustomSuccessResponseMessage<Void>> delete(@PathVariable UUID id) {
		assignmentService.deleteAssignment(id);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("Assignment deleted successfully", 200, null));
	}

	// ── Learner ──────────────────────────────────────────────

	@Operation(
			summary = "Everything handed in for one assignment",
			description = """
					No endpoint returned this, so a teacher had no way to read what learners
					had submitted: homework went in and nobody could see it.
					"""
	)
	@GetMapping("/{assignmentId}/submissions")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	public ResponseEntity<CustomSuccessResponseMessage<List<SubmissionReviewDto>>> listSubmissions(
			@PathVariable UUID assignmentId
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Submissions fetched successfully", 200,
				assignmentService.listSubmissions(assignmentId)
		));
	}

	@Operation(
			summary = "Mark a submission",
			description = """
					Records a score and any feedback. Nothing could mark a submission at
					all, and the feedback column was never written to, so a learner handed
					work in and never heard back. Feedback without a score is allowed.
					"""
	)
	@PatchMapping("/submissions/{submissionId}/grade")
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	public ResponseEntity<CustomSuccessResponseMessage<SubmissionReviewDto>> grade(
			@PathVariable UUID submissionId,
			@Valid @RequestBody GradeSubmissionRequestDto request
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Submission marked", 200, assignmentService.grade(submissionId, request)
		));
	}

	@Operation(summary = "List assignments assigned to the current learner")
	@PreAuthorize("isAuthenticated()")
	@GetMapping("/mine")
	public ResponseEntity<CustomSuccessResponseMessage<List<LearnerAssignmentResponseDto>>> mine() {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Your assignments retrieved successfully", 200, assignmentService.listMyAssignments()));
	}

	@Operation(summary = "Submit a learner's answer/files for an assignment")
	@PreAuthorize("isAuthenticated()")
	@PatchMapping("/submissions/{submissionId}/submit")
	public ResponseEntity<CustomSuccessResponseMessage<LearnerAssignmentResponseDto>> submit(
			@PathVariable UUID submissionId,
			@RequestBody SubmitAssignmentRequestDto request
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Assignment submitted successfully", 200, assignmentService.submit(submissionId, request)));
	}

	@Operation(
			summary = "Save a learner's work in progress without handing it in",
			description = """
					An answer lived in the browser until the moment it was submitted, so
					closing the tab or following a link lost it. A draft may be empty or
					half-finished; only submitting requires something to have been said.
					"""
	)
	@PreAuthorize("isAuthenticated()")
	@PatchMapping("/submissions/{submissionId}/draft")
	public ResponseEntity<CustomSuccessResponseMessage<LearnerAssignmentResponseDto>> saveDraft(
			@PathVariable UUID submissionId,
			@RequestBody SubmitAssignmentRequestDto request
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Draft saved", 200, assignmentService.saveDraft(submissionId, request)));
	}

	@Operation(
			summary = "Take a submission back so it can be corrected",
			description = """
					Submitting was immediate and final: the wrong file attached could not
					be undone by the person who did it. Refused once marked, and the work
					itself is kept.
					"""
	)
	@PreAuthorize("isAuthenticated()")
	@PatchMapping("/submissions/{submissionId}/withdraw")
	public ResponseEntity<CustomSuccessResponseMessage<LearnerAssignmentResponseDto>> withdraw(
			@PathVariable UUID submissionId
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Submission withdrawn", 200, assignmentService.withdraw(submissionId)));
	}
}
