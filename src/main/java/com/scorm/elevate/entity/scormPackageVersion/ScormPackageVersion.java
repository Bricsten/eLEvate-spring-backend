package com.scorm.elevate.entity.scormPackageVersion;

import com.scorm.elevate.enums.ScormStatus;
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
@Table(name = "scorm_package_version")
public class ScormPackageVersion {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(nullable = false)
	private UUID scormContentId;

	@Column(nullable = false)
	private Integer versionNumber;

	@Column(nullable = false)
	private String sourceType;

	@Column(nullable = false, length = 1024)
	private String packageUrl;

	@Column(length = 1024)
	private String thumbnailUrl;

	private String manifestIdentifier;

	@Column(length = 512)
	private String launchFile;

	@Enumerated(EnumType.STRING)
	private ScormVersionType scormVersion;

	@Enumerated(EnumType.STRING)
	private ScormStatus status;

	@Column(columnDefinition = "TEXT")
	private String notes;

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
