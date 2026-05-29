package com.scorm.elevate.repository.scormLessonRepository;

import com.scorm.elevate.entity.scormLesson.ScormLesson;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ScormLessonRepository extends JpaRepository<ScormLesson, UUID> {
	List<ScormLesson> findByDraftIdOrderByOrderIndexAsc(UUID draftId);
	void deleteByDraftId(UUID draftId);
}
