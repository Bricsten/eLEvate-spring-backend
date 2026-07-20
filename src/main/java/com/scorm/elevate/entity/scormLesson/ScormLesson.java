package com.scorm.elevate.entity.scormLesson;

import com.scorm.elevate.entity.scormBlock.ScormBlock;
import com.scorm.elevate.entity.scormDraft.ScormPackageDraft;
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
@Table(name = "scorm_lesson")
public class ScormLesson {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "scorm_package_draft_id", nullable = false, foreignKey = @ForeignKey(name = "fk_scorm_lesson_draft"))
	private ScormPackageDraft draft;

	@Column(nullable = false, columnDefinition = "TEXT")
	private String title;

	@Column(columnDefinition = "TEXT")
	private String summary;

	@Column(name = "content_html", columnDefinition = "TEXT")
	private String contentHtml;

	@Column(name = "order_index", nullable = false)
	private Integer orderIndex;

	@OneToMany(mappedBy = "lesson", cascade = CascadeType.ALL, orphanRemoval = true)
	@Builder.Default
	private List<ScormBlock> blocks = new ArrayList<>();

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
