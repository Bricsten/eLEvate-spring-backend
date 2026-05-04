package com.scorm.elevate.repository.scormQuizAnswerRepository;

import com.scorm.elevate.entity.scormQuizAnswer.ScormQuizAnswer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ScormQuizAnswerRepository extends JpaRepository<ScormQuizAnswer, UUID> {
	List<ScormQuizAnswer> findByQuestionIdOrderByOrderIndexAsc(UUID questionId);
	void deleteByQuestionIdIn(List<UUID> questionIds);
}
