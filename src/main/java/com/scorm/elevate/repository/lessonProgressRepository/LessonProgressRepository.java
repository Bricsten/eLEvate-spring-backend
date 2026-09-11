package com.scorm.elevate.repository.lessonProgressRepository;

import com.scorm.elevate.entity.lessonProgress.LessonProgress;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LessonProgressRepository extends JpaRepository<LessonProgress, UUID> {

	List<LessonProgress> findByLearnerIdAndCourseId(UUID learnerId, UUID courseId);

	Optional<LessonProgress> findByLearnerIdAndLessonId(UUID learnerId, UUID lessonId);

	long countByLearnerIdAndCourseId(UUID learnerId, UUID courseId);

	/** This learner's completed lessons across every course, newest first. */
	List<LessonProgress> findByLearnerIdOrderByCompletedAtDesc(
			UUID learnerId, org.springframework.data.domain.Limit limit
	);
}
