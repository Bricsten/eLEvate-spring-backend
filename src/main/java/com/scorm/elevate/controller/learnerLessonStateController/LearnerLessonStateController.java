package com.scorm.elevate.controller.learnerLessonStateController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.learnerLessonState.LearnerLessonStateDto;
import com.scorm.elevate.dtos.learnerLessonState.ResumePointDto;
import com.scorm.elevate.dtos.learnerLessonState.UpdateLearnerLessonStateRequest;
import com.scorm.elevate.service.learnerLessonStateService.LearnerLessonStateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Notes, bookmarks and the place a learner stopped.
 *
 * <p>Separate from progress: progress is the immutable record of what has been
 * finished, this is the mutable working state a learner builds up on the way.
 */
@RestController
@RequestMapping("/api/${api.version}/courses/{courseId}/lesson-state")
@RequiredArgsConstructor
@Tag(name = "Learner Lesson State", description = "Notes, bookmarks, video position and resume point")
public class LearnerLessonStateController {

	private final LearnerLessonStateService learnerLessonStateService;

	@Operation(
			summary = "Everything this learner has saved in this course",
			description = "Notes, bookmarks and video positions, one entry per lesson touched."
	)
	@GetMapping
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<List<LearnerLessonStateDto>>> list(
			@PathVariable UUID courseId
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Lesson state fetched successfully", 200, learnerLessonStateService.listForCourse(courseId)
		));
	}

	@Operation(
			summary = "Where this learner should pick up",
			description = """
					The lesson last worked on, or the next unfinished one when that is
					already complete. Returns no content when there is nothing to resume.
					"""
	)
	@GetMapping("/resume")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<ResumePointDto>> resume(@PathVariable UUID courseId) {
		return learnerLessonStateService.resumePoint(courseId)
				       .map(point -> ResponseEntity.ok(new CustomSuccessResponseMessage<>(
						       "Resume point fetched successfully", 200, point
				       )))
				       .orElseGet(() -> ResponseEntity.ok(new CustomSuccessResponseMessage<>(
						       "Nothing to resume", 200, null
				       )));
	}

	@Operation(
			summary = "Save a note, a bookmark or a video position",
			description = """
					A partial update: fields left out are not changed. The player saves a
					position every few seconds while a note may be half-typed, so an
					omitted note must not erase what is being written.
					"""
	)
	@PutMapping("/{lessonId}")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<LearnerLessonStateDto>> update(
			@PathVariable UUID courseId,
			@PathVariable UUID lessonId,
			@Valid @RequestBody UpdateLearnerLessonStateRequest request
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Saved", 200, learnerLessonStateService.update(courseId, lessonId, request)
		));
	}
}
