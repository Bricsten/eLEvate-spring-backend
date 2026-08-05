package com.scorm.elevate.entity.xapiStateDocument;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

/**
 * A single xAPI State API document: an arbitrary key/value blob scoped to
 * (activityId, agent, registration, stateId). Exported packages use it to store
 * resume data on the server so a learner can continue on a different device.
 */
@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(
        name = "xapi_state_document",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_xapi_state",
                columnNames = {"activity_id", "agent", "registration_id", "state_id"}
        )
)
public class XapiStateDocument {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "activity_id", nullable = false, columnDefinition = "TEXT")
    private String activityId;

    @Column(name = "agent", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String agent = "";

    @Column(name = "registration_id", nullable = false)
    private UUID registrationId;

    @Column(name = "state_id", nullable = false, columnDefinition = "TEXT")
    private String stateId;

    @Column(name = "content_type", nullable = false, columnDefinition = "TEXT")
    @Builder.Default
    private String contentType = "application/json";

    @Column(name = "document", nullable = false, columnDefinition = "TEXT")
    private String document;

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
