package com.scorm.elevate.dtos.assignment;

/** Result of uploading an assignment/submission file. */
public record AssignmentUploadResponseDto(
		String name,
		String key,
		String url,
		String mimeType,
		/** Shown in the attachment list so a learner can see what they sent. */
		Long sizeBytes
) {}
