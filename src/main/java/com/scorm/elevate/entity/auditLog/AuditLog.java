package com.scorm.elevate.entity.auditLog;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * One consequential thing somebody did.
 *
 * <p>Nothing recorded any of it. Access withdrawn, a role changed, a certificate
 * revoked, a course deleted — all of it happened and left no trace, so when a
 * learner asked why they had lost a course they were halfway through, the
 * honest answer was that we did not know.
 *
 * <p>The actor's email and the target's label are copied in rather than joined
 * to. Accounts get renamed and courses get deleted; a record that stops meaning
 * anything once its subject is gone is not much of a record.
 */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "audit_log")
public class AuditLog {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@Column(name = "actor_id")
	private UUID actorId;

	@Column(name = "actor_email", length = 255)
	private String actorEmail;

	@Column(name = "action", nullable = false, length = 64)
	private String action;

	@Column(name = "target_type", length = 48)
	private String targetType;

	@Column(name = "target_id")
	private UUID targetId;

	@Column(name = "target_label", length = 255)
	private String targetLabel;

	@Column(name = "detail", columnDefinition = "TEXT")
	private String detail;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@PrePersist
	void onCreate() {
		if (createdAt == null) {
			createdAt = Instant.now();
		}
	}
}
