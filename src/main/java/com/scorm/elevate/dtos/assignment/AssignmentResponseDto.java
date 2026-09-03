package com.scorm.elevate.dtos.assignment;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** An assignment as seen by the admin, with assignee/submission counts and (optionally) submissions. */
public record AssignmentResponseDto(
		UUID id,
		String title,
		String instructions,
		LocalDate dueDate,
		UUID courseId,
		Integer orderIndex,
		List<AssignmentAttachmentDto> attachments,
		int totalAssignees,
		int submittedCount,
		Instant createdAt,
		Instant updatedAt,
		List<AssignmentSubmissionResponseDto> submissions
) {}
