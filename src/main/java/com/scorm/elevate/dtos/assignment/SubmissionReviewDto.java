package com.scorm.elevate.dtos.assignment;

import com.scorm.elevate.enums.AssignmentSubmissionStatus;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * One learner's submission, as the person marking it sees it.
 *
 * <p>Nothing returned this: there was no endpoint that let a teacher read what
 * had been handed in, so work was submitted into a void.
 */
public record SubmissionReviewDto(
		UUID submissionId,
		UUID assignmentId,
		String assignmentTitle,
		LocalDate dueDate,
		UUID learnerId,
		String learnerName,
		String learnerEmail,
		AssignmentSubmissionStatus status,
		String answerText,
		List<AssignmentAttachmentDto> attachments,
		Integer score,
		String feedback,
		Instant submittedAt,
		Instant gradedAt,

		/** Handed in after the due date. */
		boolean late
) {}
