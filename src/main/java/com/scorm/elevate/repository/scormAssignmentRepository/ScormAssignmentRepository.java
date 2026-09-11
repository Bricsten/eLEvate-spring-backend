package com.scorm.elevate.repository.scormAssignmentRepository;

import com.scorm.elevate.entity.scormAssignment.ScormAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ScormAssignmentRepository extends JpaRepository<ScormAssignment, UUID> {
	Optional<ScormAssignment> findByScormContentIdAndLearnerId(UUID scormContentId, UUID learnerId);
	List<ScormAssignment> findByLearnerIdOrderByCreatedAtDesc(UUID learnerId);
	List<ScormAssignment> findByLearnerIdAndCanDownloadTrueAndAccessRevokedFalseOrderByCreatedAtDesc(UUID learnerId);
	List<ScormAssignment> findAllByOrderByCreatedAtDesc();
	List<ScormAssignment> findByScormContentIdOrderByCreatedAtDesc(UUID scormContentId);

	/** Unfinished packages due inside a window, for the reminder job. */
	List<ScormAssignment> findByAccessRevokedFalseAndStatusNotAndDueDateBetween(
			com.scorm.elevate.enums.CourseAssignmentStatus status,
			java.time.LocalDate from,
			java.time.LocalDate to
	);
}
