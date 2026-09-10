package com.scorm.elevate.entity.assignment;

import com.scorm.elevate.enums.AssignmentSubmissionStatus;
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
@Table(
		name = "assignment_submissions",
		uniqueConstraints = {
				@UniqueConstraint(
						name = "uk_assignment_submissions_assignment_learner",
						columnNames = {"assignment_id", "learner_id"}
				)
		},
		indexes = {
				@Index(name = "idx_assignment_submissions_assignment_id", columnList = "assignment_id"),
				@Index(name = "idx_assignment_submissions_learner_id", columnList = "learner_id")
		}
)
public class AssignmentSubmission {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@Column(name = "assignment_id", nullable = false)
	private UUID assignmentId;

	@Column(name = "learner_id", nullable = false)
	private UUID learnerId;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	@Builder.Default
	private AssignmentSubmissionStatus status = AssignmentSubmissionStatus.ASSIGNED;

	@Column(name = "answer_text", columnDefinition = "TEXT")
	private String answerText;

	/** JSON array of learner-submitted attachments: [{name,key,mimeType}, ...] */
	@Column(name = "attachments_json", columnDefinition = "TEXT")
	private String attachmentsJson;

	@Column(name = "feedback", columnDefinition = "TEXT")
	private String feedback;

	/**
	 * Percentage awarded, null until marked.
	 *
	 * <p>Nothing could mark a submission at all, so a learner handed work in and
	 * never heard back.
	 */
	@Column(name = "score")
	private Integer score;

	@Column(name = "graded_at")
	private Instant gradedAt;

	@Column(name = "graded_by_id")
	private UUID gradedById;

	@Column(name = "submitted_at")
	private Instant submittedAt;

	@Column(name = "created_at", updatable = false, nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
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
