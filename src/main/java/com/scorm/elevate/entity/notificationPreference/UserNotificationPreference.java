package com.scorm.elevate.entity.notificationPreference;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * What one person wants to be emailed about.
 *
 * <p>Email that cannot be turned off becomes email that gets filtered, and a
 * filtered reminder is worth less than none — so the preference ships with the
 * feature rather than after the complaints.
 *
 * <p>Grouped rather than one switch per notification type: nobody wants nine
 * toggles, and these three are the distinctions people actually make. A missing
 * row means everything is on, which is what a learner who has never opened the
 * setting expects.
 */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "user_notification_preferences")
public class UserNotificationPreference {

	@Id
	@Column(name = "user_id", updatable = false, nullable = false)
	private UUID userId;

	/** A course, a package or an assignment given to you. */
	@Builder.Default
	@Column(name = "email_new_work", nullable = false)
	private Boolean emailNewWork = Boolean.TRUE;

	/** Due soon, and overdue. */
	@Builder.Default
	@Column(name = "email_reminders", nullable = false)
	private Boolean emailReminders = Boolean.TRUE;

	/** Marks, certificates and access changes. */
	@Builder.Default
	@Column(name = "email_results", nullable = false)
	private Boolean emailResults = Boolean.TRUE;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		if (createdAt == null) createdAt = now;
		updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		updatedAt = Instant.now();
	}
}
