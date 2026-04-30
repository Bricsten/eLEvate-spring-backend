package com.scorm.elevate.entity.question;

import com.scorm.elevate.entity.module.Module;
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
		name = "questions",
		indexes = {
				@Index(name = "idx_question_module", columnList = "module_id")
		}
)
public class Question {

		@Id
		@GeneratedValue(strategy = GenerationType.UUID)
		@Column(updatable = false, nullable = false)
		private UUID id;
		
		@Column(columnDefinition = "TEXT", nullable = false)
		private String questionText;
		
		@ElementCollection
		@CollectionTable(
				name = "question_answers",
				joinColumns = @JoinColumn(name = "question_id")
		)
		@Column(name = "answer_option", nullable = false)
		@Builder.Default
		private List<String> answerOptions = new ArrayList<>();
		
		@Column(name = "correct_answer", nullable = false)
		private String correctAnswer;
		
		@ManyToOne(fetch = FetchType.LAZY)
		@JoinColumn(name = "module_id", nullable = false, foreignKey = @ForeignKey(name = "fk_question_module"))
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