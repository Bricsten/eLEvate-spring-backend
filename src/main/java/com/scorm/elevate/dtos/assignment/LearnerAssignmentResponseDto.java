package com.scorm.elevate.dtos.assignment;

import com.scorm.elevate.enums.AssignmentSubmissionStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** An assignment as seen by the learner it was assigned to, with their own submission. */
public record LearnerAssignmentResponseDto(
		UUID submissionId,
		UUID assignmentId,
		String title,
		String instructions,
		LocalDate dueDate,
		/** The course this assignment belongs to, or null when standalone. */
		UUID courseId,
		Integer orderIndex,
		List<AssignmentAttachmentDto> assignmentAttachments,
		AssignmentSubmissionStatus status,
		String answerText,
		List<AssignmentAttachmentDto> submissionAttachments,
		String feedback,
		Instant submittedAt,
		Instant createdAt,
		/** Percentage awarded, null until marked. */
		Integer score,
		Instant gradedAt
) {}
