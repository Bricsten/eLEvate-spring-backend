package com.scorm.elevate.repository.scormResourceRepository;

import com.scorm.elevate.entity.scormResource.ScormResource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ScormResourceRepository extends JpaRepository<ScormResource, UUID> {
	List<ScormResource> findByScormContentIdOrderByOrderIndexAsc(UUID scormContentId);
	void deleteByScormContentId(UUID scormContentId);
}
