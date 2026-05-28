package com.scorm.elevate.entity.scormQuizAnswer;

import com.scorm.elevate.entity.scormQuizQuestion.ScormQuizQuestion;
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
@Table(name = "scorm_quiz_answer")
public class ScormQuizAnswer {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "scorm_quiz_question_id", nullable = false, foreignKey = @ForeignKey(name = "fk_scorm_quiz_answer_question"))
	private ScormQuizQuestion question;

	@Column(name = "answer_text", nullable = false, columnDefinition = "TEXT")
	private String answerText;

	@Column(name = "is_correct", nullable = false)
	private Boolean correct;

	@Column(name = "order_index", nullable = false)
	private Integer orderIndex;

	@Column(name = "created_at", nullable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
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
