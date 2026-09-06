package com.scorm.elevate.entity.courseLesson;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/** One piece of content within a lesson: text, an image, a video, a file. */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "course_lesson_blocks")
public class CourseLessonBlock {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "lesson_id", nullable = false)
	private CourseLesson lesson;

	@Column(name = "block_type", nullable = false, length = 64)
	private String blockType;

	@Column(columnDefinition = "TEXT")
	private String title;

	@Column(name = "content_html", columnDefinition = "TEXT")
	private String contentHtml;

	@Column(name = "asset_url", length = 1024)
	private String assetUrl;

	@Builder.Default
	@Column(name = "order_index", nullable = false)
	private Integer orderIndex = 0;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	@PrePersist
	void onCreate() {
		Instant now = Instant.now();
		if (createdAt == null) createdAt = now;
		updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		updatedAt = Instant.now();
	}
}
