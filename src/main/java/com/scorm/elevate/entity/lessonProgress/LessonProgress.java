package com.scorm.elevate.entity.lessonProgress;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * One lesson finished by one learner.
 *
 * <p>The presence of the row is the fact. Course percentage is derived from these
 * rows, rather than the rows being derived from a stored percentage, which is
 * what previously let progress move backwards and never reach 100.
 */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "lesson_progress")
public class LessonProgress {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@Column(name = "learner_id", nullable = false)
	private UUID learnerId;

	@Column(name = "course_id", nullable = false)
	private UUID courseId;

	/** For a native course this is the module id; modules are its lessons. */
	@Column(name = "lesson_id", nullable = false)
	private UUID lessonId;

	@Column(name = "completed_at", nullable = false)
	private Instant completedAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		if (createdAt == null) createdAt = now;
		if (completedAt == null) completedAt = now;
	}
}
