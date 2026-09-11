package com.scorm.elevate.controller.learnerLibraryController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.learnerLibrary.ContinueLearningDto;
import com.scorm.elevate.dtos.learnerLibrary.LearnerNoteDto;
import com.scorm.elevate.dtos.learnerLibrary.LearningActivityDto;
import com.scorm.elevate.service.learnerLibraryService.LearnerLibraryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * A learner's own material, across every course they are on.
 *
 * <p>Each of these existed already, scoped to one course and reachable only from
 * inside it. Every route here answers for the signed-in learner and takes no id,
 * so there is nothing to tamper with.
 */
@RestController
@RequestMapping("/api/${api.version}/learner")
@RequiredArgsConstructor
@Tag(name = "Learner Library", description = "Notes, what to continue, and a learning record")
public class LearnerLibraryController {

	private final LearnerLibraryService learnerLibraryService;

	@Operation(
			summary = "Every note and bookmark this learner has",
			description = """
					Across all courses, most recently touched first. Notes used to be
					readable only inside the course they were written in, so revising
					meant reopening each course in turn.
					"""
	)
	@GetMapping("/notes")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<List<LearnerNoteDto>>> notes() {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Notes fetched successfully", 200, learnerLibraryService.listNotes()
		));
	}

	@Operation(
			summary = "Courses this learner is part-way through",
			description = """
					With the lesson to drop back into and the position in it. Resume
					existed only inside a course, so using it meant opening the course
					first -- the step the learner wanted help with.
					"""
	)
	@GetMapping("/continue")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<List<ContinueLearningDto>>> continueLearning() {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Continue list fetched successfully", 200, learnerLibraryService.listContinue()
		));
	}

	@Operation(
			summary = "What this learner has done, newest first",
			description = """
					Lessons finished, quizzes attempted and certificates issued. The
					platform recorded all of it and showed none of it back.
					"""
	)
	@GetMapping("/activity")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<List<LearningActivityDto>>> activity() {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Activity fetched successfully", 200, learnerLibraryService.listActivity()
		));
	}
}
