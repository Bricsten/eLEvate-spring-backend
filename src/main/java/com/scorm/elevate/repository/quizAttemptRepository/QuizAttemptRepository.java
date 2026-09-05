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
}
