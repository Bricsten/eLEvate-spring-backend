package com.scorm.elevate.repository.scormManifestRepository;

import com.scorm.elevate.entity.scormManifest.ScormManifest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ScormManifestRepository extends JpaRepository<ScormManifest, UUID> {
	Optional<ScormManifest> findByScormContentId(UUID scormContentId);
	void deleteByScormContentId(UUID scormContentId);
}
