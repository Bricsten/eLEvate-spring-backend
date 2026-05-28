package com.scorm.elevate.repository.scormQuizQuestionRepository;

import com.scorm.elevate.entity.scormQuizQuestion.ScormQuizQuestion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ScormQuizQuestionRepository extends JpaRepository<ScormQuizQuestion, UUID> {
	List<ScormQuizQuestion> findByQuizIdOrderByOrderIndexAsc(UUID quizId);
	void deleteByQuizIdIn(List<UUID> quizIds);
}
