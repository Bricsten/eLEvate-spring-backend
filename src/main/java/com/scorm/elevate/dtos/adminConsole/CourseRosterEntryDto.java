package com.scorm.elevate.dtos.adminConsole;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * One learner on a course, and how far they have got.
 *
 * <p>There was no way to ask who is on a course. The enrolment screen could put
 * people onto one, and nothing could show you who was already there — so "is
 * anybody actually doing this course?" and "who is behind?" were unanswerable
 * from the course itself.
 */
public record CourseRosterEntryDto(
		UUID learnerId,
		String name,
		String email,
		String status,
		int percentComplete,
		boolean accessRevoked,
		LocalDate dueDate,
		Instant enrolledAt
) {}
