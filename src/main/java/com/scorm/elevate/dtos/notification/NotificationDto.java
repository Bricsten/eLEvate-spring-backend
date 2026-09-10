package com.scorm.elevate.dtos.notification;

import com.scorm.elevate.enums.NotificationType;

import java.time.Instant;
import java.util.UUID;

/** One notification, as the person it belongs to sees it. */
public record NotificationDto(
		UUID id,
		NotificationType type,
		String title,
		String body,
		String link,
		boolean read,
		Instant createdAt
) {}
