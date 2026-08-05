package com.scorm.elevate.repository.scormPackageVersionRepository;

import com.scorm.elevate.entity.scormPackageVersion.ScormPackageVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScormPackageVersionRepository extends JpaRepository<ScormPackageVersion, UUID> {
	List<ScormPackageVersion> findByScormContentIdOrderByVersionNumberDesc(UUID scormContentId);
	Optional<ScormPackageVersion> findTopByScormContentIdOrderByVersionNumberDesc(UUID scormContentId);
	Optional<ScormPackageVersion> findByScormContentIdAndVersionNumber(UUID scormContentId, Integer versionNumber);
	void deleteByScormContentId(UUID scormContentId);
}
