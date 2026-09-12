package com.scorm.elevate.dtos.notification;

/**
 * What a learner wants emailed to them.
 *
 * <p>All true for anyone who has never touched the setting: being told about
 * your own work is the expected default, and silence is the surprising one.
 */
public record NotificationPreferenceDto(
		boolean emailNewWork,
		boolean emailReminders,
		boolean emailResults
) {}
