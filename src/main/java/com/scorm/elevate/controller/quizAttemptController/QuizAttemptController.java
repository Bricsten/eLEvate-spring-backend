package com.scorm.elevate.controller.quizAttemptController;
import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.quizAttempt.QuizAttemptRequestDto;
import com.scorm.elevate.dtos.quizAttempt.QuizAttemptStateDto;
import com.scorm.elevate.service.quizAttemptService.QuizAttemptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/${api.version}/quiz-attempts")
@RequiredArgsConstructor
@Tag(name = "Quiz Attempts", description = "Records quiz attempts and enforces the attempt limit")
public class QuizAttemptController {

	private final QuizAttemptService quizAttemptService;

	@Operation(summary = "Get the signed-in learner's standing on a quiz")
	@GetMapping
	public ResponseEntity<CustomSuccessResponseMessage<QuizAttemptStateDto>> getState(
			@RequestParam UUID courseId,
			@RequestParam String moduleId
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Quiz state retrieved successfully",
				HttpStatus.OK.value(),
				quizAttemptService.getState(courseId, moduleId)));
	}

	@Operation(
			summary = "Record a quiz attempt",
			description = "Rejected once the attempt allowance is spent or the quiz has been passed."
	)
	@PostMapping
	public ResponseEntity<CustomSuccessResponseMessage<QuizAttemptStateDto>> record(
			@Valid @RequestBody QuizAttemptRequestDto request
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Quiz attempt recorded successfully",
				HttpStatus.OK.value(),
				quizAttemptService.recordAttempt(request)));
	}

	@Operation(
			summary = "Give a learner their attempts back on one quiz",
			description = """
					There was no way to do this. A learner who spent their allowance was
					locked out of the quiz, and so out of completing the course, while the
					player told them to ask an administrator to reopen it -- who had no way
					to. Recorded in the audit log, since giving somebody another go at an
					assessment should have a name attached to it.
					"""
	)
	@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
	@DeleteMapping("/learners/{learnerId}")
	public ResponseEntity<CustomSuccessResponseMessage<Void>> resetAttempts(
			@PathVariable UUID learnerId,
			@RequestParam UUID courseId,
			@RequestParam String moduleId
	) {
		quizAttemptService.resetAttempts(learnerId, courseId, moduleId);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Quiz attempts reset", HttpStatus.OK.value(), null));
	}
}
