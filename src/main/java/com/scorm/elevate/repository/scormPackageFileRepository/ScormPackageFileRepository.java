package com.scorm.elevate.repository.scormPackageFileRepository;

import com.scorm.elevate.entity.scormPackageFile.ScormPackageFile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScormPackageFileRepository extends JpaRepository<ScormPackageFile, UUID> {
	List<ScormPackageFile> findByScormContentIdOrderByVersionNumberDesc(UUID scormContentId);
	Optional<ScormPackageFile> findTopByScormContentIdOrderByVersionNumberDesc(UUID scormContentId);
	void deleteByScormContentId(UUID scormContentId);
}
