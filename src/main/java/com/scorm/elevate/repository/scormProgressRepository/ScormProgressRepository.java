package com.scorm.elevate.repository.scormProgressRepository;

import com.scorm.elevate.entity.scormProgress.ScormProgress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ScormProgressRepository extends JpaRepository<ScormProgress, UUID> {
	List<ScormProgress> findByScormSessionIdOrderByCreatedAtAsc(UUID scormSessionId);
	void deleteByScormSessionIdIn(Collection<UUID> scormSessionIds);
	void deleteByScormSessionId(UUID scormSessionId);
}
