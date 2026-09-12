package com.scorm.elevate.dtos.adminConsole;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One piece of work waiting to be marked.
 *
 * <p>Submissions could only be listed one assignment at a time, so finding out
 * whether anything was waiting meant opening every assignment in turn — and the
 * answer was usually no. Work sat unmarked because nobody knew it was there.
 */
public record PendingSubmissionDto(
		UUID submissionId,
		UUID assignmentId,
		String assignmentTitle,
		LocalDate dueDate,
		UUID learnerId,
		String learnerName,
		String learnerEmail,
		Instant submittedAt
) {}
