package com.scorm.elevate.repository.scormSessionRepository;

import com.scorm.elevate.entity.scormSession.ScormSession;
import com.scorm.elevate.enums.ScormSessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScormSessionRepository extends JpaRepository<ScormSession, UUID> {
	Optional<ScormSession> findTopByScormContentIdAndLearnerIdOrderByStartedAtDesc(UUID scormContentId, UUID learnerId);
	List<ScormSession> findByScormContentId(UUID scormContentId);
	List<ScormSession> findByScormContentIdAndLearnerId(UUID scormContentId, UUID learnerId);
	List<ScormSession> findByScormContentIdOrderByLastAccessedAtDesc(UUID scormContentId);
	List<ScormSession> findTop5ByScormContentIdOrderByLastAccessedAtDesc(UUID scormContentId);
	void deleteByScormContentId(UUID scormContentId);
	long countByScormContentIdAndLearnerId(UUID scormContentId, UUID learnerId);
	long countByScormContentId(UUID scormContentId);
	long countByScormContentIdAndStatus(UUID scormContentId, ScormSessionStatus status);
}
