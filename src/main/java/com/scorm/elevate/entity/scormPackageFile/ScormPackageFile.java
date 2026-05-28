package com.scorm.elevate.entity.scormPackageFile;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity(name = "scorm_package_file")
public class ScormPackageFile {

	@Id
	@GeneratedValue(strategy = jakarta.persistence.GenerationType.UUID)
	private UUID id;

	@Column(nullable = false)
	private UUID scormContentId;

	@Column(nullable = false)
	private Integer versionNumber;

	@Column(nullable = false, length = 50)
	private String sourceType;

	@Column(nullable = false, length = 512)
	private String fileName;

	@Column(length = 255)
	private String contentType;

	private Long fileSizeBytes;

	@Column(nullable = false, length = 1024)
	private String fileUrl;

	@Column(nullable = false)
	private Boolean originalArchive;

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
