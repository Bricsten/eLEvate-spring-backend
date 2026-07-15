package com.scorm.elevate.entity.xapiStatement;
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
@Table(name = "xapi_statement")
public class XapiStatement {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID scormContentId;

    @Column(nullable = false)
    private Integer versionNumber;

    @Column(nullable = false)
    private UUID registrationId;

    @Column(nullable = false)
    private String verb;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String actorIdentifier;

    @Column(columnDefinition = "TEXT")
    private String rawStatementJson;

    @Column
    private Boolean completion;

    @Column
    private Double scoreScaled;

    @Column
    private String hostOrigin;

    @Column(nullable = false)
    private Instant recordedAt;

    @PrePersist
    protected void onCreate() {
        this.recordedAt = Instant.now();
    }
}