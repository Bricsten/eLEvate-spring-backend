package com.scorm.elevate.entity.scormDraft;

import com.scorm.elevate.entity.scormAsset.ScormAsset;
import com.scorm.elevate.entity.scormLesson.ScormLesson;
import com.scorm.elevate.entity.scormQuiz.ScormQuiz;
import com.scorm.elevate.enums.*;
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
@Table(name = "scorm_package_draft")
public class ScormPackageDraft {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@Column(nullable = false)
	private String title;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String description;

	@Column(name = "package_version", nullable = false)
	private Integer packageVersion;

	@Enumerated(EnumType.STRING)
	@Column(name = "scorm_version", nullable = false)
	private ScormVersionType scormVersion;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private CategoryType category;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private DifficultyType difficulty;

	@Column(name = "estimated_duration", nullable = false)
	private Long estimatedDuration;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String tags;

	@Column(name = "author_name", nullable = false)
	private String authorName;

	@Column(nullable = false)
	private String organization;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	private LanguageType language;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String keywords;

	@Column(columnDefinition = "TEXT")
	private String thumbnail;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false)
	@Builder.Default
	private ScormStatus status = ScormStatus.DRAFT;

	@Column(name = "source_type", nullable = false)
	@Builder.Default
	private String sourceType = "AUTHORED";

	@Column(name = "passing_score", nullable = false)
	@Builder.Default
	private Integer passingScore = 80;

	@Column(name = "max_attempts", nullable = false)
	@Builder.Default
	private Integer maxAttempts = 3;

	@Column(name = "completion_rule", nullable = false)
	@Builder.Default
	private String completionRule = "score";

	@Column(name = "allow_review", nullable = false)
	@Builder.Default
	private Boolean allowReview = true;

	@Column(name = "track_time", nullable = false)
	@Builder.Default
	private Boolean trackTime = true;

	@Column(name = "launch_file", nullable = false)
	@Builder.Default
	private String launchFile = "content/index.html";

	@OneToMany(mappedBy = "draft", cascade = CascadeType.ALL, orphanRemoval = true)
	@Builder.Default
	private List<ScormLesson> lessons = new ArrayList<>();

	@OneToMany(mappedBy = "draft", cascade = CascadeType.ALL, orphanRemoval = true)
	@Builder.Default
	private List<ScormQuiz> quizzes = new ArrayList<>();

	@OneToMany(mappedBy = "draft", cascade = CascadeType.ALL, orphanRemoval = true)
	@Builder.Default
	private List<ScormAsset> assets = new ArrayList<>();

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
