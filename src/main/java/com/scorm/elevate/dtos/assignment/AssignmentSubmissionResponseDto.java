package com.scorm.elevate.dtos.assignment;

import com.scorm.elevate.enums.AssignmentSubmissionStatus;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** A learner's submission as seen by the admin. */
public record AssignmentSubmissionResponseDto(
		UUID id,
		UUID assignmentId,
		UUID learnerId,
		String learnerName,
		String learnerEmail,
		AssignmentSubmissionStatus status,
		String answerText,
		List<AssignmentAttachmentDto> attachments,
		String feedback,
		Instant submittedAt
) {}
