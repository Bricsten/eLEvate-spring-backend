package com.scorm.elevate.entity.course;
import com.scorm.elevate.entity.module.Module;
import com.scorm.elevate.entity.review.Review;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.CompletionRuleType;
import com.scorm.elevate.enums.LanguageType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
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
@Table(name = "courses")
public class Course {

		@Id
		@GeneratedValue(strategy = GenerationType.UUID)
		@Column(updatable = false, nullable = false)
		private UUID id;
		
		@Column(nullable = false)
		private String title;
		
		@Column(nullable = false, columnDefinition = "TEXT")
		private String description;
		
				@Column(nullable = false)
		private String category;

		@Column(nullable = false)
		@Builder.Default
		private String difficulty = "Beginner";

		@Enumerated(EnumType.STRING)
		@Column(nullable = false)
		private LanguageType language;
		
		@Column(name = "estimated_duration", nullable = false)
		private Long estimatedDuration;
		
		@Column(nullable = false, columnDefinition = "TEXT")
		private String thumbnail;
		
		@OneToMany(
				mappedBy = "course",
				fetch = FetchType.LAZY,
				cascade = CascadeType.ALL,
				orphanRemoval = true
		)
		@Builder.Default
		private List<Module> modules = new ArrayList<>();
		
		@Column(name = "time_requirement", nullable = false)
		private Long timeRequirement;
		
		@Column(name = "required_lessons", nullable = false)
		private String requiredLessons;
		
	@Column(name = "due_date", nullable = true)
	private Instant dueDate;
		
		@Enumerated(EnumType.STRING)
		@Column(nullable = false)
		private CompletionRuleType completionRule;

		@Enumerated(EnumType.STRING)
		@Column(nullable = false)
		@Builder.Default
		private ContentVisibilityType visibility = ContentVisibilityType.PRIVATE;

		/**
		 * Whether this course's material may be taken off the platform.
		 *
		 * <p>Off unless somebody says otherwise. The lesson player used to offer a
		 * Download button on every lesson with no check at all, so every course was
		 * downloadable by everyone whether or not that was ever intended.
		 *
		 * <p>A course is where this belongs: its licensing, confidentiality or
		 * examination rules are what decide the answer, not the individual learner.
		 */
		@Builder.Default
		@Column(name = "allow_download", nullable = false)
		private Boolean allowDownload = Boolean.FALSE;
		
		@Column(nullable = false, precision = 10, scale = 2)
		@Builder.Default
		private BigDecimal price = BigDecimal.ZERO;
		
		@ManyToOne(fetch = FetchType.LAZY)
		@JoinColumn(name = "teacher_id", nullable = false, foreignKey = @ForeignKey(name = "fk_course_teacher"))
		private User teacher;
		
		@OneToMany(
				mappedBy = "course",
				fetch = FetchType.LAZY,
				cascade = CascadeType.ALL,
				orphanRemoval = true
		)
		@Builder.Default
		private List<Review> reviews = new ArrayList<>();

		@Column(name = "upload_video")
		private String uploadVideo;
		
		@Column(name = "upload_quiz")
		private String uploadQuiz;
		
		@Column(name = "upload_video_local")
		private String uploadVideoLocal;
		
		@Column(name = "upload_quiz_local")
		private String uploadQuizLocal;
		
		@Column(updatable = false, nullable = false)
		private Instant createdAt;
		
		@Column(nullable = false)
		private Instant updatedAt;
		
		@PrePersist
		protected void onCreate() {
			Instant now = Instant.now();
			if (this.difficulty == null || this.difficulty.isBlank()) {
				this.difficulty = "Beginner";
			}
			if (this.visibility == null) {
				this.visibility = ContentVisibilityType.PRIVATE;
			}
			this.createdAt = now;
			this.updatedAt = now;
		}
		
		@PreUpdate
		protected void onUpdate() {
			this.updatedAt = Instant.now();
		}
}
