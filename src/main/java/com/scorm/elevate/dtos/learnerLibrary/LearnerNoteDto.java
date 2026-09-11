package com.scorm.elevate.dtos.learnerLibrary;

import java.time.Instant;
import java.util.UUID;

/**
 * One note or bookmark, with enough around it to be found again.
 *
 * <p>The per-course endpoint returns a lesson id and nothing else, which is all
 * the player needs because it already knows the course it is in. Away from the
 * player that is unusable: a list of ids is not a list of notes.
 */
public record LearnerNoteDto(
		UUID courseId,
		String courseTitle,
		UUID lessonId,
		String lessonTitle,
		String moduleTitle,
		String note,
		boolean bookmarked,
		int lastPositionSeconds,
		Instant lastSeenAt
) {}
