package com.scorm.elevate.repository.quizAttemptRepository;
import com.scorm.elevate.entity.quizAttempt.QuizAttempt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface QuizAttemptRepository extends JpaRepository<QuizAttempt, UUID> {

	List<QuizAttempt> findByLearnerIdAndCourseIdAndModuleIdOrderByAttemptNumberAsc(
			UUID learnerId, UUID courseId, String moduleId
	);

	/** This learner's attempts across every course, newest first. */
	List<QuizAttempt> findByLearnerIdOrderByCreatedAtDesc(
			UUID learnerId, org.springframework.data.domain.Limit limit
	);

	/** Clears one learner's attempts on one quiz, so an administrator can reopen it. */
	long deleteByLearnerIdAndCourseIdAndModuleId(UUID learnerId, UUID courseId, String moduleId);
}
