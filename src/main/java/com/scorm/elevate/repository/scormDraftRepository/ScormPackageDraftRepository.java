package com.scorm.elevate.repository.scormDraftRepository;

import com.scorm.elevate.entity.scormDraft.ScormPackageDraft;
import com.scorm.elevate.enums.ScormStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ScormPackageDraftRepository extends JpaRepository<ScormPackageDraft, UUID> {

    List<ScormPackageDraft> findByStatusOrderByUpdatedAtDesc(ScormStatus status);
}
