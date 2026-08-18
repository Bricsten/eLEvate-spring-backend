package com.scorm.elevate.entity.scormPackageFeatures;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * Per-package xAPI activity settings, keyed by SCORM content id. Read live by exported
 * packages (so toggles/links change without re-downloading) and edited by admins.
 */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "scorm_package_features")
public class ScormPackageFeatures {

    @Id
    @Column(name = "scorm_content_id")
    private UUID scormContentId;

    @Column(name = "certificate_enabled", nullable = false)
    @Builder.Default
    private boolean certificateEnabled = true;

    @Column(name = "participation_enabled", nullable = false)
    @Builder.Default
    private boolean participationEnabled = false;

    @Column(name = "participation_prompt", columnDefinition = "TEXT")
    private String participationPrompt;

    @Column(name = "submission_enabled", nullable = false)
    @Builder.Default
    private boolean submissionEnabled = false;

    @Column(name = "submission_label", columnDefinition = "TEXT")
    private String submissionLabel;

    @Column(name = "submission_url", columnDefinition = "TEXT")
    private String submissionUrl;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}
