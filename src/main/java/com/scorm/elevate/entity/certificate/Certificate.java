package com.scorm.elevate.entity.certificate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@Entity
@Table(name = "certificates")
public class Certificate {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(updatable = false, nullable = false)
    private UUID id;

    @Column(name = "certificate_number", nullable = false, unique = true)
    private String certificateNumber;

    /**
     * When this certificate was withdrawn, null while it stands.
     *
     * <p>Withdrawing one used to mean deleting the row, which left the public
     * verification URL reporting the number as unknown -- indistinguishable from
     * a typo, and no proof the certificate ever existed.
     */
    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Column(name = "revoked_by_id")
    private UUID revokedById;

    /** Shown on the verification page, so the holder is not left guessing. */
    @Column(name = "revocation_reason", columnDefinition = "TEXT")
    private String revocationReason;

    @Column(name = "recipient_name", nullable = false)
    private String recipientName;

    @Column(name = "course_name", nullable = false)
    private String courseName;

    @Column(name = "completion_duration_minutes")
    private Long completionDurationMinutes;

    @Column(name = "learner_id")
    private UUID learnerId;

    @Column(name = "source_type")
    private String sourceType;

    @Column(name = "source_id")
    private UUID sourceId;

    @Column(name = "issue_date", nullable = false)
    private LocalDate issueDate;

    @Column(name = "template_key", nullable = false)
    private String templateKey;

    @Column(name = "template_image_url", nullable = false, columnDefinition = "TEXT")
    private String templateImageUrl;

    @Column(name = "canvas_width", nullable = false)
    private Integer canvasWidth;

    @Column(name = "canvas_height", nullable = false)
    private Integer canvasHeight;

    @Column(name = "certificate_title_x", nullable = false)
    private Integer certificateTitleX;

    @Column(name = "certificate_title_y", nullable = false)
    private Integer certificateTitleY;

    @Column(name = "certificate_title_font_size", nullable = false)
    private Integer certificateTitleFontSize;

    @Column(name = "awarded_to_x", nullable = false)
    private Integer awardedToX;

    @Column(name = "awarded_to_y", nullable = false)
    private Integer awardedToY;

    @Column(name = "awarded_to_font_size", nullable = false)
    private Integer awardedToFontSize;

    @Column(name = "recipient_name_x", nullable = false)
    private Integer recipientNameX;

    @Column(name = "recipient_name_y", nullable = false)
    private Integer recipientNameY;

    @Column(name = "recipient_rule_x", nullable = false)
    private Integer recipientRuleX;

    @Column(name = "recipient_rule_y", nullable = false)
    private Integer recipientRuleY;

    @Column(name = "recipient_rule_width", nullable = false)
    private Integer recipientRuleWidth;

    @Column(name = "completion_text_x", nullable = false)
    private Integer completionTextX;

    @Column(name = "completion_text_y", nullable = false)
    private Integer completionTextY;

    @Column(name = "completion_text_font_size", nullable = false)
    private Integer completionTextFontSize;

    @Column(name = "issue_date_x", nullable = false)
    private Integer issueDateX;

    @Column(name = "issue_date_y", nullable = false)
    private Integer issueDateY;

    @Column(name = "course_name_x")
    private Integer courseNameX;

    @Column(name = "course_name_y")
    private Integer courseNameY;

    @Column(name = "font_family", nullable = false)
    private String fontFamily;

    @Column(name = "recipient_font_size", nullable = false)
    private Integer recipientFontSize;

    @Column(name = "issue_date_font_size", nullable = false)
    private Integer issueDateFontSize;

    @Column(name = "course_font_size")
    private Integer courseFontSize;

    @Column(name = "font_color", nullable = false)
    private String fontColor;

    @Column(name = "text_align", nullable = false)
    private String textAlign;

    @Column(name = "rendered_image_url", columnDefinition = "TEXT")
    private String renderedImageUrl;

    @Column(name = "pdf_url", columnDefinition = "TEXT")
    private String pdfUrl;

    @Column(updatable = false, nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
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
