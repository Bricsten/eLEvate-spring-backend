package com.scorm.elevate.entity.scormBlock;

import com.scorm.elevate.entity.scormLesson.ScormLesson;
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
@Table(name = "scorm_block")
public class ScormBlock {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "scorm_lesson_id", nullable = false, foreignKey = @ForeignKey(name = "fk_scorm_block_lesson"))
	private ScormLesson lesson;

	@Column(name = "block_type", nullable = false)
	private String blockType;

	@Column(columnDefinition = "TEXT")
	private String title;

	@Column(name = "content_html", columnDefinition = "TEXT")
	private String contentHtml;

	@Column(name = "asset_url", length = 1024)
	private String assetUrl;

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
