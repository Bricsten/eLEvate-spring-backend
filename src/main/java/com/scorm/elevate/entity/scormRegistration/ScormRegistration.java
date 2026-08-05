package com.scorm.elevate.entity.scormRegistration;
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
@Table(name = "scorm_registration")
public class ScormRegistration {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID scormContentId;

    @Column(nullable = false)
    private Integer versionNumber;

    @Column(nullable = false)
    private Instant issuedAt;

    @Column
    private String issuedTo;

    @Column(name = "ingest_token", length = 128)
    private String ingestToken;

    @PrePersist
    protected void onCreate() {
        this.issuedAt = Instant.now();
    }
}
