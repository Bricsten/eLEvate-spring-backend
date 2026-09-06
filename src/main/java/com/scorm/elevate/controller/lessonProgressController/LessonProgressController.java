package com.scorm.elevate.controller.lessonProgressController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.lessonProgress.CourseProgressDto;
import com.scorm.elevate.service.lessonProgressService.LessonProgressService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Records what a learner has finished, and reports where that leaves them.
 *
 * <p>Completing the last lesson completes the course and issues the certificate,
 * so the learner never has to claim either.
 */
@RestController
@RequestMapping("/api/${api.version}/courses/{courseId}/progress")
@RequiredArgsConstructor
@Tag(name = "Course Progress", description = "Per-lesson completion, course progress and automatic certification")
public class LessonProgressController {

	private final LessonProgressService lessonProgressService;

	@Operation(
			summary = "Get this learner's progress through a course",
			description = "Which lessons are done, how far through they are, and which lesson comes next."
	)
	@GetMapping
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<CourseProgressDto>> getProgress(@PathVariable UUID courseId) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Progress fetched successfully", 200, lessonProgressService.getProgress(courseId)
		));
	}

	@Operation(
			summary = "Mark a lesson finished",
			description = """
					Records the lesson as complete and returns the resulting course progress.

					Repeating the call is harmless: completing a lesson twice is one fact, not
					two, so a replayed request cannot inflate progress. When this completes the
					last outstanding requirement the course is marked complete and a certificate
					is issued, which the response reports.
					"""
	)
	@PostMapping("/lessons/{lessonId}/complete")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<CourseProgressDto>> completeLesson(
			@PathVariable UUID courseId,
			@PathVariable UUID lessonId
	) {
		CourseProgressDto progress = lessonProgressService.completeLesson(courseId, lessonId);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				progress.courseComplete() ? "Course complete" : "Lesson complete", 200, progress
		));
	}
}
