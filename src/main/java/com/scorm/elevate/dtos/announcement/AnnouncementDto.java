package com.scorm.elevate.dtos.announcement;

import java.time.Instant;
import java.util.UUID;

/** One thing that was said, and how far it reached. */
public record AnnouncementDto(
		UUID id,
		String title,
		String body,
		UUID courseId,
		String courseTitle,
		String sentByEmail,
		int recipientCount,
		Instant createdAt
) {}
