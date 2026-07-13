package com.scorm.elevate.dtos.scormAssignment;

import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record AssignScormRequestDto(
		@NotNull(message = "SCORM content ID is required")
		UUID scormContentId,

		@NotEmpty(message = "At least one learner must be selected")
		List<@NotNull UUID> learnerIds,

		@FutureOrPresent(message = "Due date must be today or in the future")
		LocalDate dueDate,

		Boolean notifyLearners,

		Boolean canDownload
) {}
