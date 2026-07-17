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

    @Column(columnDefinition = "TEXT")
    private String actorIdentifier;

    @Column(columnDefinition = "TEXT")
    private String rawStatementJson;

    @Column(name = "statement_id", length = 64)
    private String statementId;

    @Column
    private Boolean completion;

    @Column
    private Double scoreScaled;

    @Column
    private String hostOrigin;

    @Column(name = "lrs_delivery_status", length = 32)
    @Builder.Default
    private String lrsDeliveryStatus = "pending";

    @Column(name = "lrs_response_code")
    private Integer lrsResponseCode;

    @Column(name = "lrs_error_message", columnDefinition = "TEXT")
    private String lrsErrorMessage;

    @Column(name = "retry_count", nullable = false)
    @Builder.Default
    private Integer retryCount = 0;

    @Column(nullable = false)
    private Instant recordedAt;

    @PrePersist
    protected void onCreate() {
        this.recordedAt = Instant.now();
    }
}