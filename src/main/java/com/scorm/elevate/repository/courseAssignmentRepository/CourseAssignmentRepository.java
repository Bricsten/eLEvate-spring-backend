package com.scorm.elevate.repository.courseAssignmentRepository;

import com.scorm.elevate.entity.courseAssignment.CourseAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CourseAssignmentRepository extends JpaRepository<CourseAssignment, UUID> {
	Optional<CourseAssignment> findByCourseIdAndLearnerId(UUID courseId, UUID learnerId);
	List<CourseAssignment> findByLearnerIdOrderByCreatedAtDesc(UUID learnerId);
	List<CourseAssignment> findByCourseIdOrderByCreatedAtDesc(UUID courseId);

	/** The course's active cohort: learners whose access has not been revoked. */
	List<CourseAssignment> findByCourseIdAndAccessRevokedFalse(UUID courseId);
	List<CourseAssignment> findAllByOrderByCreatedAtDesc();
	List<CourseAssignment> findByLearnerIdAndAccessRevokedTrueOrderByCreatedAtDesc(UUID learnerId);
}
