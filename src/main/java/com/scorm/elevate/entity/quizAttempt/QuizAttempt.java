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

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@PrePersist
	void onCreate() {
		if (createdAt == null) createdAt = Instant.now();
	}
}
