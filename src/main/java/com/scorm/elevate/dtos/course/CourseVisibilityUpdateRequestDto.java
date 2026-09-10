package com.scorm.elevate.dtos.course;

import com.scorm.elevate.enums.ContentVisibilityType;
import jakarta.validation.constraints.NotNull;

/**
 * Publishes or unpublishes a course.
 *
 * <p>A course's visibility is what decides whether learners can find it in
 * Explore and enrol themselves, so it is the publish switch. It could only be
 * changed by resubmitting the whole course as multipart form data, which is why
 * there was no way to take a course back down.
 */
public record CourseVisibilityUpdateRequestDto(
		@NotNull(message = "Visibility is required") ContentVisibilityType visibility
) {}
