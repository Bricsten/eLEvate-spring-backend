package com.scorm.elevate.repository.participationSubmissionRepository;

import com.scorm.elevate.entity.participationSubmission.ParticipationSubmission;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ParticipationSubmissionRepository extends JpaRepository<ParticipationSubmission, UUID> {
}
