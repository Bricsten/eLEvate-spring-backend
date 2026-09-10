package com.scorm.elevate.entity.courseAssignment;

import com.scorm.elevate.enums.CourseAssignmentStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(
		name = "course_assignments",
		uniqueConstraints = {
				@UniqueConstraint(
						name = "uk_course_assignments_course_learner",
						columnNames = {"course_id", "learner_id"}
				)
		},
		indexes = {
				@Index(name = "idx_course_assignments_course_id", columnList = "course_id"),
				@Index(name = "idx_course_assignments_learner_id", columnList = "learner_id")
		}
)
public class CourseAssignment {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@Column(name = "course_id", nullable = false)
	private UUID courseId;

	@Column(name = "learner_id", nullable = false)
	private UUID learnerId;

	@Column(name = "assigned_by_id", nullable = false)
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

	@Column(name = "access_revoked", nullable = false)
	@Builder.Default
	private Boolean accessRevoked = Boolean.FALSE;

	/**
	 * Whether this learner may download the course material.
	 *
	 * <p>Off unless granted. Downloading takes the whole course offline -- outline,
	 * notes and media -- so it is a decision somebody makes, not the default a
	 * learner gets for being enrolled.
	 */
	@Builder.Default
	@Column(name = "can_download", nullable = false)
	private Boolean canDownload = Boolean.FALSE;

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
		if (this.accessRevoked == null) {
			this.accessRevoked = Boolean.FALSE;
		}
	}

	@PreUpdate
	protected void onUpdate() {
		this.updatedAt = Instant.now();
	}
}
