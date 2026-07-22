package com.scorm.elevate.entity.lrsConfiguration;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Entity
@Table(name = "lrs_configuration")
public class LrsConfiguration {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "endpoint_url", nullable = false, length = 2000)
    private String endpointUrl;

    @Column(name = "auth_type", nullable = false, length = 32)
    @Builder.Default
    private String authType = "basic";

    @Column(length = 255)
    private String username;

    @Column(name = "password_encrypted", columnDefinition = "TEXT")
    private String passwordEncrypted;

    @Column(name = "bearer_token_encrypted", columnDefinition = "TEXT")
    private String bearerTokenEncrypted;

    @Column(nullable = false)
    @Builder.Default
    private Boolean enabled = false;

    @Column(name = "last_test_at")
    private Instant lastTestAt;

    @Column(name = "last_test_status", length = 32)
    private String lastTestStatus;

    @Column(name = "last_test_message", columnDefinition = "TEXT")
    private String lastTestMessage;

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
