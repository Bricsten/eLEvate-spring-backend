package com.scorm.elevate.entity.scormSession;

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
@Table(name = "scorm_session")
public class ScormSession {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false)
	private UUID scormContentId;

	@Column(nullable = false)
	private UUID learnerId;

	@Column(nullable = false)
	private String mode;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private ScormSessionStatus status;

	@Column(nullable = false)
	private Integer progress;

	private Integer score;

	@Column(columnDefinition = "TEXT")
	private String location;

	@Column(columnDefinition = "TEXT")
	private String suspendData;

	private String successStatus;

	private String completionStatus;

	private Long durationSeconds;

	@Column(nullable = false)
	private Integer attemptNumber;

	@Column(nullable = false)
	private Instant startedAt;

	@Column(nullable = false)
	private Instant lastAccessedAt;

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
		if (this.lastAccessedAt == null) {
			this.lastAccessedAt = now;
		}
	}

	@PreUpdate
	protected void onUpdate() {
		this.updatedAt = Instant.now();
	}
}
