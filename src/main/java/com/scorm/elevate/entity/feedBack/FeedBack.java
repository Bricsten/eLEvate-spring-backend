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
