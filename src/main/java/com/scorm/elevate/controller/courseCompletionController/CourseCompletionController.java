package com.scorm.elevate.controller.courseCompletionController;
import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.courseCompletion.CourseCompletionStatusDto;
import com.scorm.elevate.service.courseCompletionService.CourseCompletionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/${api.version}/courses/{courseId}/completion")
@RequiredArgsConstructor
@Tag(name = "Course Completion", description = "What a learner still has to do to complete a course")
public class CourseCompletionController {

	private final CourseCompletionService courseCompletionService;

	@Operation(
			summary = "Explain a learner's completion status",
			description = "Each requirement, whether it is met, and what remains if not."
	)
	@GetMapping
	public ResponseEntity<CustomSuccessResponseMessage<CourseCompletionStatusDto>> getStatus(
			@PathVariable UUID courseId
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Completion status retrieved successfully",
				HttpStatus.OK.value(),
				courseCompletionService.getStatus(courseId)));
	}
}
