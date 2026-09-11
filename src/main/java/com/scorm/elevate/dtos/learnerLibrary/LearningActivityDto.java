package com.scorm.elevate.dtos.learnerLibrary;

import java.time.Instant;
import java.util.UUID;

/**
 * One thing a learner did, for their own record.
 *
 * <p>The platform recorded all of this and showed none of it back. A learner
 * could see a percentage and a certificate, but not what they had actually done
 * or when -- which is what anyone asked to account for their training needs.
 */
public record LearningActivityDto(
		/** LESSON_COMPLETED, QUIZ_PASSED, QUIZ_FAILED, COURSE_COMPLETED, CERTIFICATE_ISSUED. */
		String type,
		Instant occurredAt,
		String title,
		String detail,
		UUID courseId,
		String courseTitle,
		/** Where to go to see it again, when there is somewhere. */
		String link
) {}
