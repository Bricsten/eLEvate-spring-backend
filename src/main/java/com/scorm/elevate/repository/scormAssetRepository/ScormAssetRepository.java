package com.scorm.elevate.repository.scormAssetRepository;

import com.scorm.elevate.entity.scormAsset.ScormAsset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ScormAssetRepository extends JpaRepository<ScormAsset, UUID> {
	List<ScormAsset> findByDraftIdOrderByOrderIndexAsc(UUID draftId);
	void deleteByDraftId(UUID draftId);
}
