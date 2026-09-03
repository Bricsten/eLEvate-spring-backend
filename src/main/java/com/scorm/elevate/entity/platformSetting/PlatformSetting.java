package com.scorm.elevate.entity.platformSetting;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;

/**
 * A single platform configuration value, stored as text under a stable key.
 *
 * <p>Kept open-ended deliberately: the settings screen spans ten sections and
 * grows, and a column per setting would mean a migration for every new toggle.
 */
@Entity
@Table(name = "platform_settings")
@Getter
@Setter
public class PlatformSetting {

    @Id
    @Column(name = "setting_key", nullable = false, updatable = false, length = 191)
    private String settingKey;

    @Column(name = "setting_value", columnDefinition = "TEXT")
    private String settingValue;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    @Column(name = "updated_by")
    private String updatedBy;
}
