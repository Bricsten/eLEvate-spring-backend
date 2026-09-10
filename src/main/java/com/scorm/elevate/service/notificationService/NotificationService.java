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
		}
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
