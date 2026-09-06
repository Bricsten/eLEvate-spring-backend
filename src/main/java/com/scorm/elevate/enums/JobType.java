package com.scorm.elevate.enums;

/** The kinds of work that can be queued. */
public enum JobType {
	/** Create a SCORM package from an authored or uploaded ZIP. */
	SCORM_PACKAGE_CREATE,
	/** Import a SCORM ZIP produced by another LMS or authoring tool. */
	SCORM_PACKAGE_IMPORT
}
