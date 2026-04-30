package com.scorm.elevate.entity.quiz;

import com.scorm.elevate.entity.module.Module;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(
		name = "quizzes",
		indexes = {
				@Index(name = "idx_quiz_module", columnList = "module_id")
		}
)
public class Quiz {

		@Id
		@GeneratedValue(strategy = GenerationType.UUID)
		@Column(updatable = false, nullable = false)
		private UUID id;
		
		@Column(nullable = false)
		private String title;
		
		@Column(columnDefinition = "TEXT", nullable = false)
		private String description;
		
		@Column(name = "passing_score", nullable = false)
		@Builder.Default
		private Integer passingScore = 70;
		
		@Column(name = "time_limit_minutes")
		private Integer timeLimitMinutes;
		
		@ManyToOne(fetch = FetchType.LAZY)
		@JoinColumn(name = "module_id", nullable = false, foreignKey = @ForeignKey(name = "fk_quiz_module"))
		private Module module;
		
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