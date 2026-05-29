package com.scorm.elevate.repository.scormBlockRepository;

import com.scorm.elevate.entity.scormBlock.ScormBlock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ScormBlockRepository extends JpaRepository<ScormBlock, UUID> {
	List<ScormBlock> findByLessonIdOrderByOrderIndexAsc(UUID lessonId);
	void deleteByLessonIdIn(List<UUID> lessonIds);
}
