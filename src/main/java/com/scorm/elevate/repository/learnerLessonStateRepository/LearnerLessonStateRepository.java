package com.scorm.elevate.repository.learnerLessonStateRepository;

import com.scorm.elevate.entity.learnerLessonState.LearnerLessonState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LearnerLessonStateRepository extends JpaRepository<LearnerLessonState, UUID> {

	List<LearnerLessonState> findByLearnerIdAndCourseId(UUID learnerId, UUID courseId);

	Optional<LearnerLessonState> findByLearnerIdAndLessonId(UUID learnerId, UUID lessonId);

	/** "Where was I?" -- the lesson this learner touched most recently here. */
	Optional<LearnerLessonState> findTopByLearnerIdAndCourseIdOrderByLastSeenAtDesc(UUID learnerId, UUID courseId);

	/** Everything this learner has saved anywhere, most recently touched first. */
	List<LearnerLessonState> findByLearnerIdOrderByLastSeenAtDesc(UUID learnerId);
}
