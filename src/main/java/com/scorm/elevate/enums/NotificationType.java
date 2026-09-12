package com.scorm.elevate.enums;

/** What a notification is about, so the reader can tell them apart at a glance. */
public enum NotificationType {
	COURSE_ASSIGNED,
	PACKAGE_ASSIGNED,
	ASSIGNMENT_ASSIGNED,
	ASSIGNMENT_GRADED,
	COURSE_COMPLETED,
	CERTIFICATE_ISSUED,
	ACCESS_REVOKED,
	/** Due soon and not finished. */
	DUE_SOON,
	/** Past its due date and not finished. */
	OVERDUE,
	/** Something a person chose to say, rather than the software reacting. */
	ANNOUNCEMENT
}
