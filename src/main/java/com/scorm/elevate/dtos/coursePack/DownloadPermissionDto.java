package com.scorm.elevate.dtos.coursePack;

/**
 * Whether the signed-in user may take this course's material away, and why not.
 *
 * <p>The reason is carried so the interface can say something true instead of
 * hiding a control and leaving the learner to guess. The rule lives on the
 * server and is asked for rather than reimplemented in the browser, so what the
 * button does and what the download endpoint allows cannot drift apart.
 */
public record DownloadPermissionDto(
		boolean allowed,
		/** Null when allowed. */
		String reason
) {}
