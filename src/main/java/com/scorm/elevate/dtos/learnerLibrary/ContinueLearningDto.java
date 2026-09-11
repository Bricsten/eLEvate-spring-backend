package com.scorm.elevate.dtos.learnerLibrary;

import java.time.Instant;
import java.util.UUID;

/**
 * One course a learner is part-way through, and where to drop them back into it.
 *
 * <p>Resume existed only inside a course, so using it meant opening the course
 * first -- which is the step the learner wanted help with.
 */
public record ContinueLearningDto(
		UUID courseId,
		String courseTitle,
		String thumbnail,
		UUID lessonId,
		String lessonTitle,
		String moduleTitle,
		int lastPositionSeconds,
		int percentComplete,
		java.time.LocalDate dueDate,
		Instant lastSeenAt
) {}
