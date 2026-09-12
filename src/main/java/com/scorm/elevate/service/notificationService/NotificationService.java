package com.scorm.elevate.service.notificationService;

import com.scorm.elevate.dtos.notification.NotificationDto;
import com.scorm.elevate.entity.notification.Notification;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.NotificationType;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.notificationRepository.NotificationRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Telling people what happened to them.
 *
 * <p>Nothing did. Assigning a course or a piece of homework took a
 * notifyLearners flag that no service read -- the browser sent it as true and
 * the platform did nothing with it. Marking work notified nobody, so a teacher's
 * feedback sat in the database until the learner happened to look. Certificates
 * were issued in silence.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

	/** More than anybody reads in one sitting, and small enough to send at once. */
	private static final int MAX_LISTED = 50;

	private final NotificationRepository notificationRepository;
	private final UserRepository userRepository;
	private final NotificationEmailSender notificationEmailSender;
	private final com.scorm.elevate.repository.notificationPreferenceRepository.UserNotificationPreferenceRepository preferenceRepository;

	/**
	 * Records something worth telling a person.
	 *
	 * <p>In its own transaction, and never allowed to throw: a notification that
	 * cannot be written must not roll back the assignment or the mark that
	 * prompted it. Being told late is a nuisance; losing the mark is not.
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void notify(UUID userId, NotificationType type, String title, String body, String link) {
		if (userId == null) {
			return;
		}

		try {
			notificationRepository.save(Notification.builder()
					.userId(userId)
					.type(type)
					.title(title)
					.body(body)
					.link(link)
					.build());
		} catch (RuntimeException failure) {
			log.error("Could not record a {} notification for {}: {}", type, userId, failure.getMessage());
			return;
		}

		notificationEmailSender.send(userId, type, title, body, link);
	}

	/**
	 * Records something that must be said at most once.
	 *
	 * <p>Reminders are the case: a job that runs hourly would otherwise re-send
	 * the same "due in three days" every hour until it was due. The key names
	 * what is being said -- who, about what, in which window -- and a unique
	 * index refuses the second attempt, so two instances of the job racing on
	 * the same row cannot both win.
	 *
	 * <p>Returns whether it was recorded, so a caller can count what it actually
	 * sent rather than what it tried to.
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public boolean notifyOnce(
			UUID userId,
			NotificationType type,
			String title,
			String body,
			String link,
			String dedupeKey
	) {
		if (userId == null || dedupeKey == null || dedupeKey.isBlank()) {
			return false;
		}

		try {
			// saveAndFlush, not save: the unique index is what makes a reminder
			// send once, and a deferred flush would surface the duplicate at commit
			// -- after the email had already gone out, once per run.
			notificationRepository.saveAndFlush(Notification.builder()
					.userId(userId)
					.type(type)
					.title(title)
					.body(body)
					.link(link)
					.dedupeKey(dedupeKey)
					.build());

			notificationEmailSender.send(userId, type, title, body, link);
			return true;
		} catch (DataIntegrityViolationException alreadySaid) {
			// The expected outcome on every run after the first.
			return false;
		} catch (RuntimeException failure) {
			log.error("Could not record a {} notification for {}: {}", type, userId, failure.getMessage());
			return false;
		}
	}

	/**
	 * What this learner wants emailed to them.
	 *
	 * <p>Everything on for anyone who has never opened the setting: being told
	 * about your own work is the expected default, and silence is the
	 * surprising one.
	 */
	@Transactional(readOnly = true)
	public com.scorm.elevate.dtos.notification.NotificationPreferenceDto myPreferences() {
		return preferences(currentUser().getId());
	}

	private com.scorm.elevate.dtos.notification.NotificationPreferenceDto preferences(UUID userId) {
		return preferenceRepository.findById(userId)
				       .map(preference -> new com.scorm.elevate.dtos.notification.NotificationPreferenceDto(
						       Boolean.TRUE.equals(preference.getEmailNewWork()),
						       Boolean.TRUE.equals(preference.getEmailReminders()),
						       Boolean.TRUE.equals(preference.getEmailResults())
				       ))
				       .orElse(new com.scorm.elevate.dtos.notification.NotificationPreferenceDto(true, true, true));
	}

	/** Saves the learner's own choices. Creates the row the first time. */
	@Transactional
	public com.scorm.elevate.dtos.notification.NotificationPreferenceDto updateMyPreferences(
			com.scorm.elevate.dtos.notification.NotificationPreferenceDto request
	) {
		UUID userId = currentUser().getId();

		com.scorm.elevate.entity.notificationPreference.UserNotificationPreference preference =
				preferenceRepository.findById(userId)
						.orElseGet(() -> com.scorm.elevate.entity.notificationPreference.UserNotificationPreference
								.builder()
								.userId(userId)
								.build());

		preference.setEmailNewWork(request.emailNewWork());
		preference.setEmailReminders(request.emailReminders());
		preference.setEmailResults(request.emailResults());
		preferenceRepository.save(preference);

		return preferences(userId);
	}

	/** The same thing told to several people, one row each. */
	public void notifyAll(List<UUID> userIds, NotificationType type, String title, String body, String link) {
		if (userIds == null) {
			return;
		}
		userIds.forEach(userId -> notify(userId, type, title, body, link));
	}

	@Transactional(readOnly = true)
	public List<NotificationDto> listMine() {
		return notificationRepository
				       .findByUserIdOrderByCreatedAtDesc(currentUser().getId(), Limit.of(MAX_LISTED))
				       .stream()
				       .map(this::toDto)
				       .toList();
	}

	@Transactional(readOnly = true)
	public long unreadCount() {
		return notificationRepository.countByUserIdAndReadAtIsNull(currentUser().getId());
	}

	@Transactional
	public void markRead(UUID notificationId) {
		User user = currentUser();
		Notification notification = notificationRepository.findById(notificationId)
				                            .orElseThrow(() -> new NotFoundException("Notification not found"));

		// Reading somebody else's notifications is not a thing, even by guessing an id.
		if (!notification.getUserId().equals(user.getId())) {
			throw new NotFoundException("Notification not found");
		}

		if (notification.getReadAt() == null) {
			notification.setReadAt(Instant.now());
			notificationRepository.save(notification);
		}
	}

	@Transactional
	public int markAllRead() {
		return notificationRepository.markAllRead(currentUser().getId(), Instant.now());
	}

	private NotificationDto toDto(Notification notification) {
		return new NotificationDto(
				notification.getId(),
				notification.getType(),
				notification.getTitle(),
				notification.getBody(),
				notification.getLink(),
				notification.getReadAt() != null,
				notification.getCreatedAt()
		);
	}

	private User currentUser() {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || authentication.getName() == null) {
			throw new NotFoundException("No authenticated user.");
		}
		return userRepository.findByEmail(authentication.getName())
				       .orElseThrow(() -> new NotFoundException("Authenticated user not found."));
	}
}
