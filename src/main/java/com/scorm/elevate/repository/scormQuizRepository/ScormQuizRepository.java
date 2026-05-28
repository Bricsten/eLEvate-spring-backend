package com.scorm.elevate.repository.scormQuizRepository;

import com.scorm.elevate.entity.scormQuiz.ScormQuiz;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ScormQuizRepository extends JpaRepository<ScormQuiz, UUID> {
	List<ScormQuiz> findByDraftIdOrderByOrderIndexAsc(UUID draftId);
	void deleteByDraftId(UUID draftId);
}
