package com.scorm.elevate.entity.feedBack;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "feedback")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeedBack {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;
	
	private String fullName;
	
	private String email;

	@Column(name = "course_id")
	private String courseId;

	@Column(name = "course_title")
	private String courseTitle;
	
	/** The lesson it is about, when the report came from inside one. */
	@Column(name = "lesson_id")
	private String lessonId;

	@Column(name = "lesson_title")
	private String lessonTitle;

	/**
	 * What kind of problem, so a broken video can be told from a disagreement
	 * with a quiz answer without reading every message.
	 */
	@Column(name = "category", length = 32)
	private String category;

	@Column(columnDefinition = "TEXT")
	private String message;

	/**
	 * OPEN or RESOLVED.
	 *
	 * <p>The only thing that could be done with a report was to delete it, which
	 * loses the report and tells the reporter nothing. Now that reports carry the
	 * lesson they came from there are more of them, and no way to work through
	 * them.
	 */
	@Builder.Default
	@Column(name = "status", nullable = false, length = 16)
	private String status = "OPEN";

	/** What was done about it, shown back to whoever reads the report next. */
	@Column(name = "resolution", columnDefinition = "TEXT")
	private String resolution;

	@Column(name = "resolved_at")
	private Instant resolvedAt;

	@Column(name = "resolved_by_id")
	private UUID resolvedById;
	
	private Instant createdAt;
	
	private Instant updatedAt;
	
	@PrePersist
	protected void onCreate() {
		this.createdAt = Instant.now();
	}
	
	@PreUpdate
	protected void onUpdate() {
		this.updatedAt = Instant.now();
	}
}
