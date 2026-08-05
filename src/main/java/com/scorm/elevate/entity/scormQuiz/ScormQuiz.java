package com.scorm.elevate.entity.scormQuiz;

import com.scorm.elevate.entity.scormDraft.ScormPackageDraft;
import com.scorm.elevate.entity.scormQuizQuestion.ScormQuizQuestion;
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
@Table(name = "scorm_quiz")
public class ScormQuiz {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "scorm_package_draft_id", nullable = false, foreignKey = @ForeignKey(name = "fk_scorm_quiz_draft"))
	private ScormPackageDraft draft;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String title;

	@Column(columnDefinition = "TEXT")
	private String description;

	@Column(name = "passing_score", nullable = false)
	@Builder.Default
	private Integer passingScore = 80;

	@Column(name = "shuffle_questions", nullable = false)
	@Builder.Default
	private Boolean shuffleQuestions = false;

	@Column(name = "order_index", nullable = false)
	private Integer orderIndex;

	@OneToMany(mappedBy = "quiz", cascade = CascadeType.ALL, orphanRemoval = true)
	@Builder.Default
	private List<ScormQuizQuestion> questions = new ArrayList<>();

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
