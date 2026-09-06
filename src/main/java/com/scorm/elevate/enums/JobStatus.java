package com.scorm.elevate.enums;

/** Lifecycle of a queued background job. */
public enum JobStatus {
	/** Accepted and persisted, waiting for a worker slot. */
	QUEUED,
	/** Claimed by a worker and currently executing. */
	RUNNING,
	SUCCEEDED,
	FAILED,
	/** Cancelled by the owner before it started. A running job is not interrupted. */
	CANCELLED;

	public boolean isTerminal() {
		return this == SUCCEEDED || this == FAILED || this == CANCELLED;
	}
}
