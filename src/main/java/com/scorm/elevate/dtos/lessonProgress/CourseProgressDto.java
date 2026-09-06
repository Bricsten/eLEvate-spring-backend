package com.scorm.elevate.dtos.lessonProgress;

import java.util.List;
import java.util.UUID;

/**
 * What the learner's course page needs in one call: which lessons are done, how
 * far through they are, and whether finishing this lesson finished the course.
 */
public record CourseProgressDto(
		UUID courseId,
		List<UUID> completedLessonIds,
		int completedLessons,
		int totalLessons,
		int percentComplete,

		/** True once every lesson is done and every required quiz is passed. */
		boolean courseComplete,

		/** Set when completing this lesson issued a certificate. */
		boolean certificateIssued,

		/** The next unfinished lesson, so the player can move the learner on. */
		UUID nextLessonId
) {}
