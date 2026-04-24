package com.scorm.elevate.entity.review;

import com.scorm.elevate.entity.course.Course;
import com.scorm.elevate.entity.user.User;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(
		name = "reviews",
		indexes = {
				@Index(columnList = "student_id", name = "idx_reviews_student_id"),
				@Index(columnList = "rating",     name = "idx_reviews_rating"),
				@Index(columnList = "created_at", name = "idx_reviews_created_at")
		}
)
public class Review {

		@Id
		@GeneratedValue(strategy = GenerationType.UUID)
		@UuidGenerator
		@Column(updatable = false, nullable = false)
		private UUID id;
		
		@ManyToOne(fetch = FetchType.LAZY)
		@JoinColumn(name = "student_id", nullable = false, foreignKey = @ForeignKey(name = "fk_reviews_student"))
		private User student;

		@ManyToOne(fetch = FetchType.LAZY)
		@JoinColumn(name = "course_id", nullable = false, foreignKey = @ForeignKey(name = "fk_reviews_course"))
		private Course course;
		
		@Column(length = 500,name = "image_url")
		private String imageURL;
		
		@Column(columnDefinition = "TEXT")
		private String description;
		
		@Column(nullable = false)
		@Builder.Default
		private Integer rating = 0;
		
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