package com.scorm.elevate.entity.notification;

import com.scorm.elevate.enums.NotificationType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * One thing the platform has to tell somebody.
 *
 * <p>Nothing told anyone anything before: assigning work took a notifyLearners
 * flag no service read, marking work notified nobody, and certificates were
 * issued in silence.
 */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "notifications")
public class Notification {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@Column(name = "user_id", nullable = false)
	private UUID userId;

	@Enumerated(EnumType.STRING)
	@Column(name = "type", nullable = false, length = 48)
	private NotificationType type;

	@Column(name = "title", nullable = false, length = 200)
	private String title;

	@Column(name = "body", columnDefinition = "TEXT")
	private String body;

	/** Where to go when it is clicked, relative to the app. */
	@Column(name = "link", length = 500)
	private String link;

	/**
	 * Names what is being said, when saying it twice would be wrong.
	 *
	 * <p>Null for everything sent as it happens: a course assigned twice is two
	 * events. Set by reminders, which a scheduled job would otherwise re-send on
	 * every run; the unique index refuses the duplicate.
	 */
	@Column(name = "dedupe_key", length = 200)
	private String dedupeKey;

	@Column(name = "read_at")
	private Instant readAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@PrePersist
	void onCreate() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}
}
