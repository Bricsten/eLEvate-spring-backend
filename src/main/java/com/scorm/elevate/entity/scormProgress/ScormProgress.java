package com.scorm.elevate.entity.scormProgress;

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
@Table(name = "scorm_progress")
public class ScormProgress {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false)
	private UUID scormSessionId;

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
	private Instant createdAt;

	@Column(nullable = false)
	private Instant updatedAt;

	@PrePersist
	protected void onCreate() {
		Instant now = Instant.now();
		this.createdAt = now;
		this.updatedAt = now;
	}

	@PreUpdate
	protected void onUpdate() {
		this.updatedAt = Instant.now();
	}
}
