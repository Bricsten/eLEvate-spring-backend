package com.scorm.elevate.enums;

/**
 * Where a piece of homework has got to.
 *
 * <p>There were two values, ASSIGNED and SUBMITTED, and nothing could express
 * "marked" -- because nothing could mark anything. A learner submitted and never
 * heard back.
 */
public enum AssignmentSubmissionStatus {
	/** Given to the learner; nothing handed in yet. */
	ASSIGNED,
	/** Handed in and waiting to be marked. */
	SUBMITTED,
	/** Marked, with a score and any feedback the marker left. */
	GRADED
}
