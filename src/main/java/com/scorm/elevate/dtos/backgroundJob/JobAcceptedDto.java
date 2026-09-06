package com.scorm.elevate.dtos.backgroundJob;

import com.scorm.elevate.enums.JobStatus;

import java.util.UUID;

/** The 202 body: enough for the browser to start polling immediately. */
public record JobAcceptedDto(
		UUID jobId,
		JobStatus status,
		String statusUrl
) {}
