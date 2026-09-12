package com.scorm.elevate.dtos.learnerLessonState;

import java.time.Instant;
import java.util.UUID;

/** A learner's working state inside one lesson. */
public record LearnerLessonStateDto(
		UUID lessonId,
		String note,
		boolean bookmarked,
		int lastPositionSeconds,
		int lastPage,
		Instant lastSeenAt
) {}
