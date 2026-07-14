package com.scorm.elevate.entity.blacklistedToken;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.Instant;
@Entity
@Table(name = "blacklisted_tokens")
@Getter
@Setter
public class BlacklistedToken {

    @Id
    @Column(nullable = false, updatable = false)
    private String tokenHash;

    @Column(nullable = false)
    private Instant expiresAt;
}