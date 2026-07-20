package com.scorm.elevate.entity.scormAsset;

import com.scorm.elevate.entity.scormDraft.ScormPackageDraft;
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
@Table(name = "scorm_asset")
public class ScormAsset {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	@Column(updatable = false, nullable = false)
	private UUID id;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "scorm_package_draft_id", nullable = false, foreignKey = @ForeignKey(name = "fk_scorm_asset_draft"))
	private ScormPackageDraft draft;

	@Column(name = "asset_name", nullable = false, columnDefinition = "TEXT")
	private String assetName;

	@Column(name = "mime_type")
	private String mimeType;

	@Column(name = "asset_url", columnDefinition = "TEXT")
	private String assetUrl;

	@Column(name = "asset_size_bytes")
	private Long assetSizeBytes;

	@Column(columnDefinition = "TEXT")
	private String description;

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
