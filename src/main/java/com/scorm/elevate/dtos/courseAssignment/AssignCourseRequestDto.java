package com.scorm.elevate.dtos.courseAssignment;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AssignCourseRequestDto(
		@NotNull(message = "Course ID is required")
		UUID courseId,

		@NotEmpty(message = "At least one learner must be selected")
		List<@NotNull UUID> learnerIds,

		@FutureOrPresent(message = "Due date must be today or in the future")
		LocalDate dueDate,

		Boolean notifyLearners,

		/**
		 * Whether these learners may take the course material offline.
		 *
		 * <p>Off unless asked for. Downloading hands over the whole course, so it is
		 * a decision somebody makes rather than something enrolment implies.
		 */
		Boolean canDownload
) {}
