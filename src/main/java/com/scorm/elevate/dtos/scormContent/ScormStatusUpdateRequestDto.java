package com.scorm.elevate.dtos.scormContent;
import com.scorm.elevate.enums.ScormStatus;
import jakarta.validation.constraints.NotNull;

/**
 * Requests a lifecycle transition for a SCORM package (publish, unpublish,
 * archive or return to draft).
 */
public record ScormStatusUpdateRequestDto(
		@NotNull(message = "A target status must be provided")
		ScormStatus status
) {}
