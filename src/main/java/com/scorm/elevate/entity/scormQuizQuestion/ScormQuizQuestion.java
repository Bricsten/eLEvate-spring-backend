package com.scorm.elevate.entity.scormQuizQuestion;

import com.scorm.elevate.entity.scormQuiz.ScormQuiz;
import com.scorm.elevate.entity.scormQuizAnswer.ScormQuizAnswer;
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
@Table(name = "scorm_quiz_question")
public class ScormQuizQuestion {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "scorm_quiz_id", nullable = false, foreignKey = @ForeignKey(name = "fk_scorm_quiz_question_quiz"))
	private ScormQuiz quiz;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String prompt;

	@Column(name = "question_type", nullable = false)
	private String questionType;

	@Column(name = "correct_answer", columnDefinition = "TEXT")
	private String correctAnswer;

	@Column(nullable = false)
	@Builder.Default
	private Integer points = 1;

	@Column(name = "order_index", nullable = false)
	private Integer orderIndex;

	@OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
	@Builder.Default
	private List<ScormQuizAnswer> answers = new ArrayList<>();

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
