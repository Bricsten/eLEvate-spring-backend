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

	/**
	 * Unfinished work with a due date inside a window, for the reminder job.
	 *
	 * <p>Excludes revoked access: reminding somebody about a course they can no
	 * longer open is worse than saying nothing.
	 */
	List<CourseAssignment> findByAccessRevokedFalseAndStatusNotAndDueDateBetween(
			com.scorm.elevate.enums.CourseAssignmentStatus status,
			java.time.LocalDate from,
			java.time.LocalDate to
	);
}
