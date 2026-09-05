package com.scorm.elevate.dtos.assignment;

import jakarta.validation.constraints.NotBlank;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CreateAssignmentRequestDto(

		@NotBlank(message = "Assignment title is required")
		String title,

		String instructions,

		LocalDate dueDate,

		/** Optional: the course this assignment sits inside. */
		UUID courseId,

		/** Position within the course's item sequence. */
		Integer orderIndex,

		List<AssignmentAttachmentDto> attachments,

		/**
		 * Explicit recipients. Optional when courseId is set: the assignment then
		 * goes to everyone enrolled on that course, so an author does not have to
		 * reselect a cohort the course already knows.
		 */
		List<UUID> learnerIds
) {}
