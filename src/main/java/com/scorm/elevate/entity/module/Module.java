package com.scorm.elevate.entity.module;

import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.question.Question;
import com.scorm.elevate.entity.quiz.Quiz;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(
		name = "modules",
		indexes = {
				@Index(name = "idx_module_course", columnList = "course_id")
		}
)
public class Module {
		
		@Id
		@GeneratedValue(strategy = GenerationType.UUID)
		@Column(updatable = false, nullable = false)
		private UUID id;
		
		@Column(nullable = false)
		private String title;
		
		@Column(columnDefinition = "TEXT")
		private String description;
		
		@Column(name = "content_url", columnDefinition = "TEXT")
		private String contentUrl;
		
		@Column(name = "upload_video", columnDefinition = "TEXT")
		private String uploadVideo;

		/** JSON array of this module's media: [{"type":"Video|PDF","url":"...","title":"..."}, ...] */
		@Column(name = "media_items", columnDefinition = "TEXT")
		private String mediaItemsJson;
		
		/**
		 * Lessons within this module. Empty for modules authored before lessons
		 * existed, which continue to behave as a single unit of content.
		 */
		@Builder.Default
		@OneToMany(
				mappedBy = "module",
				cascade = CascadeType.ALL,
				orphanRemoval = true
		)
		@OrderBy("orderIndex ASC")
		private List<com.scorm.elevate.entity.courseLesson.CourseLesson> lessons = new ArrayList<>();

		@OneToMany(
				mappedBy = "module",
				fetch = FetchType.LAZY,
				cascade = CascadeType.ALL,
				orphanRemoval = true
		)
		@Builder.Default
		private List<Quiz> quizzes = new ArrayList<>();
		
		@OneToMany(
				mappedBy = "module",
				fetch = FetchType.LAZY,
				cascade = CascadeType.ALL,
				orphanRemoval = true
		)
		@Builder.Default
		private List<Question> questions = new ArrayList<>();
		
		@ManyToOne(fetch = FetchType.LAZY)
		@JoinColumn(name = "course_id", nullable = false, foreignKey = @ForeignKey(name = "fk_module_course"))
		private Course course;
		
		@Column(updatable = false, nullable = false)
		private Instant createdAt;
		
		@Column(nullable = false)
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
