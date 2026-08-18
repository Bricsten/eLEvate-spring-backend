package com.scorm.elevate.entity.participationSubmission;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/** A learner's response to a package's participation activity (text and/or an uploaded file). */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "participation_submission")
public class ParticipationSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "scorm_content_id", nullable = false)
    private UUID scormContentId;

    @Column(name = "registration_id", nullable = false)
    private UUID registrationId;

    @Column(name = "actor_identifier", columnDefinition = "TEXT")
    private String actorIdentifier;

    @Column(name = "learner_name", columnDefinition = "TEXT")
    private String learnerName;

    @Column(name = "response_text", columnDefinition = "TEXT")
    private String responseText;

    @Column(name = "uploaded_file_url", columnDefinition = "TEXT")
    private String uploadedFileUrl;

    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;

    @PrePersist
    protected void onCreate() {
        this.submittedAt = Instant.now();
    }
}
