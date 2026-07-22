package com.scorm.elevate.dtos.assignment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record CreateAssignmentRequestDto(

		@NotBlank(message = "Assignment title is required")
		String title,

		String instructions,

		LocalDate dueDate,

		List<AssignmentAttachmentDto> attachments,

		@NotEmpty(message = "Select at least one learner to assign to")
		List<UUID> learnerIds
) {}
