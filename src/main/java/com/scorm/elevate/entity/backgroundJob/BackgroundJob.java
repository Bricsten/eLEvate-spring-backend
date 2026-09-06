package com.scorm.elevate.entity.backgroundJob;

import com.scorm.elevate.enums.JobStatus;
import com.scorm.elevate.enums.JobType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * One unit of work that outlives the request that asked for it.
 *
 * <p>The row is the queue: a job is created QUEUED, claimed by the worker, and
 * updated as it progresses. Keeping it in the database rather than in memory is
 * what lets progress survive a page refresh and a job survive a redeploy.
 */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "background_jobs")
public class BackgroundJob {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@Enumerated(EnumType.STRING)
	@Column(name = "job_type", nullable = false, length = 64)
	private JobType jobType;

	@Builder.Default
	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 24)
	private JobStatus status = JobStatus.QUEUED;

	/** 0-100. Reported by the worker at each real stage, never interpolated. */
	@Builder.Default
	@Column(nullable = false)
	private Integer progress = 0;

	/** Human-readable description of what is happening right now. */
	@Column(length = 255)
	private String stage;

	@Column(name = "resource_id")
	private UUID resourceId;

	@Column(name = "resource_label", length = 512)
	private String resourceLabel;

	@Column(name = "owner_id")
	private UUID ownerId;

	/** Serialised inputs the worker needs, including staged file paths. */
	@Column(name = "payload_json", columnDefinition = "TEXT")
	private String payloadJson;

	@Column(name = "result_json", columnDefinition = "TEXT")
	private String resultJson;

	@Column(name = "error_message", columnDefinition = "TEXT")
	private String errorMessage;

	@Builder.Default
	@Column(nullable = false)
	private Integer attempts = 0;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "started_at")
	private Instant startedAt;

	@Column(name = "finished_at")
	private Instant finishedAt;

	/** Also the worker's heartbeat; see the reaper in the queue worker. */
	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		if (createdAt == null) createdAt = now;
		if (updatedAt == null) updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		updatedAt = Instant.now();
	}
}
