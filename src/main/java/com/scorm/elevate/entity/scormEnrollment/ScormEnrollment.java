package com.scorm.elevate.entity.scormEnrollment;

import com.scorm.elevate.enums.ScormSessionStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "scorm_enrollment")
public class ScormEnrollment {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false)
	private UUID scormContentId;

	@Column(nullable = false)
	private UUID learnerId;

	private UUID currentSessionId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ScormSessionStatus status;

	@Column(nullable = false)
	private Integer progress;

	private Integer score;

	@Column(nullable = false)
	private Integer attemptCount;

	private Instant startedAt;

	private Instant lastLaunchAt;

	private Instant completedAt;

	@Column(nullable = false)
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@PrePersist
	protected void onCreate() {
		Instant now = Instant.now();
		this.createdAt = now;
		this.updatedAt = now;
		if (this.startedAt == null) {
			this.startedAt = now;
		}
		if (this.lastLaunchAt == null) {
			this.lastLaunchAt = now;
		}
	}

	@PreUpdate
	protected void onUpdate() {
		this.updatedAt = Instant.now();
	}
}
