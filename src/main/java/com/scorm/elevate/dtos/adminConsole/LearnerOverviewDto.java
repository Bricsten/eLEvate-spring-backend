package com.scorm.elevate.dtos.adminConsole;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * One learner, in one place.
 *
 * <p>Answering "how is this person getting on?" meant a course list, a progress
 * screen, a certificates tab and an assignments screen, each filtered by hand.
 * The question a manager actually asks had no screen of its own.
 */
public record LearnerOverviewDto(
		UUID learnerId,
		String name,
		String email,
		boolean blocked,
		Instant joinedAt,
		List<CourseStandingDto> courses,
		int certificatesEarned,
		int assignmentsOutstanding,
		Instant lastSeenAt
) {
	/** Where the learner has got to on one course. */
	public record CourseStandingDto(
			UUID courseId,
			String courseTitle,
			String status,
			int percentComplete,
			boolean accessRevoked,
			java.time.LocalDate dueDate
	) {}
}
