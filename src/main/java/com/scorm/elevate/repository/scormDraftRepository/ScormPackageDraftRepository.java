package com.scorm.elevate.repository.scormDraftRepository;

import com.scorm.elevate.entity.scormDraft.ScormPackageDraft;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ScormPackageDraftRepository extends JpaRepository<ScormPackageDraft, UUID> {
}
