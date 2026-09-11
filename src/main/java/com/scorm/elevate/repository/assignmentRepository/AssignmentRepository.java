package com.scorm.elevate.repository.assignmentRepository;

import com.scorm.elevate.entity.assignment.Assignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AssignmentRepository extends JpaRepository<Assignment, UUID> {

	List<Assignment> findAllByOrderByCreatedAtDesc();

	/** A course's assignments in the order the author arranged them. */
	List<Assignment> findByCourseIdOrderByOrderIndexAscCreatedAtAsc(UUID courseId);

	/** Assignments with a due date inside a window, for the reminder job. */
	List<Assignment> findByDueDateBetween(java.time.LocalDate from, java.time.LocalDate to);
}
