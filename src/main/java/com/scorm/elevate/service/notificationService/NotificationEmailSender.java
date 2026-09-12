package com.scorm.elevate.service.notificationService;

import com.scorm.elevate.config.emailTemplateConfig.EmailTemplateConfig;
import com.scorm.elevate.enums.NotificationType;
import com.scorm.elevate.repository.notificationPreferenceRepository.UserNotificationPreferenceRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * The second attempt at reaching somebody.
 *
 * <p>Everything the platform had to say lived behind a bell, and the only mail
 * it ever sent was about signing in. That makes a reminder useless to exactly
 * the person it is for: somebody who has not opened the platform this week is
 * the one who needs telling that their assignment is due on Friday, and the one
 * guaranteed not to see it.
 *
 * <p>Its own bean rather than a method on NotificationService, because Spring
 * proxies beans and not private calls within one — an {@code @Async} method
 * invoked from inside the same class runs on the caller's thread, and would
 * hold the notification's transaction open for the length of an HTTP call to
 * Resend, retries and rate-limit backoff included.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEmailSender {

	private final UserNotificationPreferenceRepository preferenceRepository;
	private final UserRepository userRepository;
	private final EmailTemplateConfig emailTemplateConfig;

	/**
	 * Which groups are worth an email.
	 *
	 * <p>Not everything is. A notification is there to be found when you next
	 * look; an email interrupts. These are the ones where the interruption is the
	 * point, and each group can be switched off.
	 */
	static boolean isNewWork(NotificationType type) {
		return type == NotificationType.COURSE_ASSIGNED
				       || type == NotificationType.PACKAGE_ASSIGNED
				       || type == NotificationType.ASSIGNMENT_ASSIGNED;
	}

	static boolean isReminder(NotificationType type) {
		return type == NotificationType.DUE_SOON || type == NotificationType.OVERDUE;
	}

	static boolean isResult(NotificationType type) {
		return type == NotificationType.ASSIGNMENT_GRADED
				       || type == NotificationType.COURSE_COMPLETED
				       || type == NotificationType.CERTIFICATE_ISSUED
				       || type == NotificationType.ACCESS_REVOKED;
	}

	/**
	 * Sends one, if the person wants it.
	 *
	 * <p>Never throws. The row in the notifications table is the notification;
	 * mail is a courtesy on top of it, and Resend being down must not roll back
	 * the assignment that prompted it.
	 */
	@Async
	@Transactional(propagation = Propagation.NOT_SUPPORTED, readOnly = true)
	public void send(UUID userId, NotificationType type, String title, String body, String link) {
		if (userId == null) {
			return;
		}

		try {
			boolean wanted = preferenceRepository.findById(userId)
					                 .map(preference -> {
						                 if (isNewWork(type)) return Boolean.TRUE.equals(preference.getEmailNewWork());
						                 if (isReminder(type)) return Boolean.TRUE.equals(preference.getEmailReminders());
						                 if (isResult(type)) return Boolean.TRUE.equals(preference.getEmailResults());
						                 return false;
					                 })
					                 // No row means the learner has never opened the setting, and
					                 // being told about your own work is the expected default.
					                 .orElse(isNewWork(type) || isReminder(type) || isResult(type));

			if (!wanted) {
				return;
			}

			userRepository.findById(userId).ifPresent(user -> emailTemplateConfig.sendNotificationEmail(
					user.getEmail(),
					user.getFirstName(),
					title,
					body,
					link
			));
		} catch (RuntimeException failure) {
			log.error("Could not email a {} notification to {}: {}", type, userId, failure.getMessage());
		}
	}
}
