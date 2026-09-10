package com.scorm.elevate.enums;

/** The kinds of work that can be queued. */
public enum JobType {
	/** Create a SCORM package from an authored or uploaded ZIP. */
	SCORM_PACKAGE_CREATE,
	/** Import a SCORM ZIP produced by another LMS or authoring tool. */
	SCORM_PACKAGE_IMPORT,
	/** Send account invitations, paced to the mail provider's rate limit. */
	BULK_INVITE;

	/** Whether this kind of job works on a file staged by the request that queued it. */
	public boolean usesStagedFiles() {
		return this == SCORM_PACKAGE_CREATE || this == SCORM_PACKAGE_IMPORT;
	}
}
