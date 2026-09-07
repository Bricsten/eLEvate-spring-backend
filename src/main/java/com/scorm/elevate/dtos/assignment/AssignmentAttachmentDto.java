package com.scorm.elevate.dtos.assignment;

/**
 * A file attached to an assignment or a submission. On upload the client receives
 * a key + url; it sends back name/key/mimeType on create/submit, and reads a fresh
 * url on every fetch (keys are re-signed so links never expire).
 */
public record AssignmentAttachmentDto(
		String name,
		String key,
		String url,
		String mimeType,
		/** Displayed alongside the name; null for attachments stored before this. */
		Long sizeBytes
) {}
