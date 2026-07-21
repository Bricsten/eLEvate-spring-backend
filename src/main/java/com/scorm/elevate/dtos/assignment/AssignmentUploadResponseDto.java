package com.scorm.elevate.dtos.assignment;

/** Result of uploading an assignment/submission file. */
public record AssignmentUploadResponseDto(
		String name,
		String key,
		String url,
		String mimeType
) {}
