package com.scorm.elevate.entity.scormResource;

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
@Table(name = "scorm_resource")
public class ScormResource {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false)
	private UUID scormContentId;

	private UUID scormManifestId;

	private String resourceIdentifier;

	@Column(length = 1024)
	private String href;

	private String resourceType;

	private String scormType;

	private String title;

	@Column(nullable = false)
	private boolean launchable;

	@Column(nullable = false)
	private Integer orderIndex;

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
