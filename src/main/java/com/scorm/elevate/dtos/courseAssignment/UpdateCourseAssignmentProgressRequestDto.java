package com.scorm.elevate.dtos.courseAssignment;

import com.scorm.elevate.enums.CourseAssignmentStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record UpdateCourseAssignmentProgressRequestDto(
		@NotNull(message = "Progress is required")
		@Min(value = 0, message = "Progress cannot be less than 0")
		@Max(value = 100, message = "Progress cannot be greater than 100")
		Integer progress,

		CourseAssignmentStatus status,

		Instant completedAt
) {}
