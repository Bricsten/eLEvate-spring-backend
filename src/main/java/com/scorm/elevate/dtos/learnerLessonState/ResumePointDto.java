package com.scorm.elevate.dtos.learnerLessonState;

import java.util.UUID;

/**
 * Where to put a learner when they open a course again.
 *
 * <p>Returning to a course used to land at the top of it, so anyone continuing a
 * course had to remember where they were and scroll to find it.
 */
public record ResumePointDto(
		UUID lessonId,
		String lessonTitle,
		String moduleTitle,
		int lastPositionSeconds,
		boolean lessonCompleted
) {}
