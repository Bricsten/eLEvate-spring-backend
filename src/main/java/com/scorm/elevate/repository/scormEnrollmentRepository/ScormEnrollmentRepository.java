package com.scorm.elevate.repository.scormEnrollmentRepository;

import com.scorm.elevate.entity.scormEnrollment.ScormEnrollment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ScormEnrollmentRepository extends JpaRepository<ScormEnrollment, UUID> {
	Optional<ScormEnrollment> findByScormContentIdAndLearnerId(UUID scormContentId, UUID learnerId);
	void deleteByScormContentId(UUID scormContentId);
}
