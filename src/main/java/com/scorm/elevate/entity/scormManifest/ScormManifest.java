package com.scorm.elevate.entity.scormManifest;

import com.scorm.elevate.enums.ScormVersionType;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "scorm_manifest")
public class ScormManifest {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false, unique = true)
	private UUID scormContentId;

	private String identifier;

	private String title;

	@Column(columnDefinition = "TEXT")
	private String description;

	@Column(length = 512)
	private String launchFile;

	@Enumerated(EnumType.STRING)
	@Column(name = "scorm_version")
	private ScormVersionType scormVersion;

	@Column(nullable = false)
	private Integer resourceCount;

	@Column(columnDefinition = "TEXT")
	private String rawManifestXml;

	@Column(nullable = false)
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
