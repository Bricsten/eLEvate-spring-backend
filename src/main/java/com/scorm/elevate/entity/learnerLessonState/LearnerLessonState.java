package com.scorm.elevate.entity.learnerLessonState;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * What a learner accumulates inside a lesson, as opposed to finishing it.
 *
 * <p>Completion lives in LessonProgress and is immutable. This is the mutable
 * half -- where they got to in a video, the note they were taking, whether they
 * flagged it to come back to -- which was previously not kept at all, so leaving
 * a course mid-lesson lost the place and the note with it.
 */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "learner_lesson_state")
public class LearnerLessonState {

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

	/**
	 * The learner's own note.
	 *
	 * <p>TEXT rather than {@code @Lob}: a Lob on a String maps to a Postgres oid
	 * and reads back as a number.
	 */
	@Column(name = "note", columnDefinition = "TEXT")
	private String note;

	/** Flagged to return to -- rarely the same lesson they stopped at. */
	@Builder.Default
	@Column(name = "bookmarked", nullable = false)
	private Boolean bookmarked = false;

	/** Seconds into the lesson's video, so a long recording resumes in place. */
	@Builder.Default
	@Column(name = "last_position_seconds", nullable = false)
	private Integer lastPositionSeconds = 0;

	/**
	 * The page a learner reached in a PDF lesson.
	 *
	 * <p>The place in a video was saved every few seconds and restored; the
	 * equivalent for a document was never stored at all, so a two hundred page
	 * handbook reopened at page one every time.
	 *
	 * <p>Zero means never opened, so page one is not mistaken for a real place.
	 */
	@Builder.Default
	@Column(name = "last_page", nullable = false)
	private Integer lastPage = 0;

	@Column(name = "last_seen_at", nullable = false)
	private Instant lastSeenAt;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		if (createdAt == null) createdAt = now;
		if (lastSeenAt == null) lastSeenAt = now;
		updatedAt = now;
		if (bookmarked == null) bookmarked = false;
		if (lastPositionSeconds == null) lastPositionSeconds = 0;
	}

	@PreUpdate
	void onUpdate() {
		updatedAt = Instant.now();
	}
}
