package com.scorm.elevate.entity.quizAttempt;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;
import java.util.UUID;

/** One recorded attempt at a course module's quiz by one learner. */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "quiz_attempts")
public class QuizAttempt {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@Column(name = "course_id", nullable = false)
	private UUID courseId;

	/** Module identifiers come from the course structure and are not UUIDs. */
	@Column(name = "module_id", nullable = false, length = 191)
	private String moduleId;

	@Column(name = "learner_id", nullable = false)
	private UUID learnerId;

	@Column(name = "attempt_number", nullable = false)
	private Integer attemptNumber;

	@Column(nullable = false)
	private Integer score;

	@Builder.Default
	@Column(nullable = false)
	private Boolean passed = Boolean.FALSE;

	/**
	 * What the learner chose, per question.
	 *
	 * <p>TEXT rather than a Lob: a Lob on a String maps to a Postgres oid and
	 * reads back as a number. Kept so an attempt can be reviewed -- the breakdown
	 * used to appear once in a dialog and then be gone for good.
	 */
	@Column(name = "answers_json", columnDefinition = "TEXT")
	private String answersJson;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@PrePersist
	void onCreate() {
		if (createdAt == null) createdAt = Instant.now();
	}
}
