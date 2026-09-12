package com.scorm.elevate.entity.announcement;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Something a person chose to say to learners.
 *
 * <p>Every notification the platform sent was the software reacting to
 * something — work assigned, a deadline near, a mark recorded. Nobody could
 * simply say a thing: not that the deadline had moved, not that a video was
 * being replaced, not that the building was shut on Friday. An administrator
 * with something to tell two hundred learners had to leave the platform.
 *
 * <p>Kept as its own record rather than only as the notifications it produced,
 * because "what did we send, to whom, and when" is asked long after the
 * individual notifications have been read.
 */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "announcements")
public class Announcement {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@Column(name = "title", nullable = false, length = 200)
	private String title;

	@Column(name = "body", nullable = false, columnDefinition = "TEXT")
	private String body;

	/** Null means everyone; set means the learners on one course. */
	@Column(name = "course_id")
	private UUID courseId;

	@Column(name = "sent_by_id")
	private UUID sentById;

	@Column(name = "sent_by_email", length = 255)
	private String sentByEmail;

	/** How many it actually reached, which is not always how many were expected. */
	@Builder.Default
	@Column(name = "recipient_count", nullable = false)
	private Integer recipientCount = 0;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@PrePersist
	void onCreate() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}
}
