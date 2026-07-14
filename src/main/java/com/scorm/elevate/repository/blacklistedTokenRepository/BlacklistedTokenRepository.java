package com.scorm.elevate.repository.blacklistedTokenRepository;
import com.scorm.elevate.entity.blacklistedToken.BlacklistedToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import java.time.Instant;
public interface BlacklistedTokenRepository extends JpaRepository<BlacklistedToken, String> {

    @Modifying
    @Query("DELETE FROM BlacklistedToken t WHERE t.expiresAt < :now")
    int deleteAllExpired(Instant now);
}