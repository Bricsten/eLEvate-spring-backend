package com.scorm.elevate.entity.scormAssignment;

import com.scorm.elevate.enums.CourseAssignmentStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(
		name = "scorm_assignments",
		uniqueConstraints = {
				@UniqueConstraint(
						name = "uk_scorm_assignments_scorm_learner",
						columnNames = {"scorm_content_id", "learner_id"}
				)
		},
		indexes = {
				@Index(name = "idx_scorm_assignments_scorm_content_id", columnList = "scorm_content_id"),
				@Index(name = "idx_scorm_assignments_learner_id", columnList = "learner_id")
		}
)
public class ScormAssignment {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@Column(name = "scorm_content_id", nullable = false)
	private UUID scormContentId;

	@Column(name = "learner_id", nullable = false)
	private UUID learnerId;

	@Column(name = "assigned_by_id")
	private UUID assignedById;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CourseAssignmentStatus status;

	@Column(nullable = false)
	@Builder.Default
	private Integer progress = 0;

	@Column(name = "due_date")
	private LocalDate dueDate;

	@Column(name = "completed_at")
	private Instant completedAt;

	@Column(name = "can_download", nullable = false)
	@Builder.Default
	private Boolean canDownload = Boolean.FALSE;

	@Column(name = "access_revoked", nullable = false)
	@Builder.Default
	private Boolean accessRevoked = Boolean.FALSE;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@PrePersist
	protected void onCreate() {
		Instant now = Instant.now();
		this.createdAt = now;
		this.updatedAt = now;
		if (this.status == null) {
			this.status = CourseAssignmentStatus.ASSIGNED;
		}
		if (this.progress == null) {
			this.progress = 0;
		}
		if (this.canDownload == null) {
			this.canDownload = Boolean.FALSE;
		}
		if (this.accessRevoked == null) {
			this.accessRevoked = Boolean.FALSE;
		}
	}

	@PreUpdate
	protected void onUpdate() {
		this.updatedAt = Instant.now();
	}
}
