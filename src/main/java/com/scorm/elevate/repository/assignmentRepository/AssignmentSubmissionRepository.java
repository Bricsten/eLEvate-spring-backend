package com.scorm.elevate.repository.assignmentRepository;

import com.scorm.elevate.entity.assignment.AssignmentSubmission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AssignmentSubmissionRepository extends JpaRepository<AssignmentSubmission, UUID> {

	List<AssignmentSubmission> findByAssignmentIdOrderByCreatedAtAsc(UUID assignmentId);

	List<AssignmentSubmission> findByLearnerIdOrderByCreatedAtDesc(UUID learnerId);

	Optional<AssignmentSubmission> findByIdAndLearnerId(UUID id, UUID learnerId);

	long countByAssignmentId(UUID assignmentId);

	long countByAssignmentIdAndStatus(UUID assignmentId, com.scorm.elevate.enums.AssignmentSubmissionStatus status);

	/** Everything not yet handed in for a set of assignments, for the reminder job. */
	List<AssignmentSubmission> findByAssignmentIdInAndStatus(
			java.util.Collection<UUID> assignmentIds,
			com.scorm.elevate.enums.AssignmentSubmissionStatus status
	);

	/** Everything waiting to be marked, newest first, across all assignments. */
	List<AssignmentSubmission> findByStatusOrderBySubmittedAtDesc(
			com.scorm.elevate.enums.AssignmentSubmissionStatus status
	);

	long countByLearnerIdAndStatus(UUID learnerId, com.scorm.elevate.enums.AssignmentSubmissionStatus status);
}
