package com.scorm.elevate.entity.courseLesson;

import com.scorm.elevate.entity.module.Module;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * One sitting's worth of content inside a module.
 *
 * <p>Modelled on the SCORM authoring lesson so the two builders behave the same
 * way: a title, a summary, rich text, and an ordered list of content blocks.
 */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "course_lessons")
public class CourseLesson {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "module_id", nullable = false)
	private Module module;

	@Column(nullable = false, length = 500)
	private String title;

	@Column(columnDefinition = "TEXT")
	private String summary;

	@Column(name = "content_html", columnDefinition = "TEXT")
	private String contentHtml;

	@Column(name = "media_url", columnDefinition = "TEXT")
	private String mediaUrl;

	@Column(name = "media_type", length = 64)
	private String mediaType;

	/**
	 * A WebVTT caption track for the lesson video.
	 *
	 * <p>The player rendered an empty <track kind="captions"> element, so the
	 * browser offered a captions control that turned nothing on -- the
	 * accommodation was advertised and did not exist.
	 */
	@Column(name = "captions_url", length = 1000)
	private String captionsUrl;

	@Column(name = "duration_minutes")
	private Integer durationMinutes;

	/**
	 * Lombok's builder ignores field initialisers, so without @Builder.Default a
	 * built lesson would carry null into a NOT NULL column.
	 */
	@Builder.Default
	@Column(name = "order_index", nullable = false)
	private Integer orderIndex = 0;

	@Builder.Default
	@OneToMany(mappedBy = "lesson", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("orderIndex ASC")
	private List<CourseLessonBlock> blocks = new ArrayList<>();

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
