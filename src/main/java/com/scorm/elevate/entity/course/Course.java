package com.scorm.elevate.entity.course;
import com.scorm.elevate.entity.review.Review;
import com.scorm.elevate.entity.user.User;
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
		
		@Column(nullable = false)
		private String description;
		
		@Enumerated(EnumType.STRING)
		private CategoryType category;
		
		@Enumerated(EnumType.STRING)
		private LanguageType language;
		
		@Column(name = "estimated_duration", nullable = false)
		private Long estimatedDuration;
		
		@Column(nullable = false)
		private String thumbnail; // An image to be uploaded

        @Column(name = "time_requirement", nullable = false)
        private Long timeRequirement;
		
		@Column(name = "required_lessons", nullable = false)
		private String requiredLessons;

		@Column(name = "due_date", nullable = false)
		private Instant dueDate;
		
		@Enumerated(EnumType.STRING)
		private CompletionRuleType completionRule;

		@Column(nullable = false, precision = 10, scale = 2)
		@Builder.Default
		private BigDecimal price = BigDecimal.ZERO;
		
		@Column(nullable = false)
		private String uploadVideo; // Document format via PDF, EXCEL etc
		
		@Column(nullable = false)
		private String uploadQuiz; // Document format via PDF, EXCEL etc
		
		@ManyToOne(fetch = FetchType.LAZY)
		@JoinColumn(name = "teacher_id", nullable = false)
		private User teacher;

		@OneToMany(
				mappedBy = "course",
				fetch = FetchType.LAZY,
				cascade = CascadeType.ALL,
				orphanRemoval = true
		)
		@Builder.Default
		private List <Review> reviews = new ArrayList <> ();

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
			this.createdAt = now;
			this.updatedAt = now;
		}
		
		@PreUpdate
		protected void onUpdate() {
			this.updatedAt = Instant.now();
		}
}
