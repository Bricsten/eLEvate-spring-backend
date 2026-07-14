package com.scorm.elevate.service.tokenBlacklistService;
import com.scorm.elevate.entity.blacklistedToken.BlacklistedToken;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.repository.blacklistedTokenRepository.BlacklistedTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;

@Slf4j
@Service
@RequiredArgsConstructor
public class TokenBlacklistService {

    private final BlacklistedTokenRepository blacklistedTokenRepository;

    @Transactional
    public void invalidateToken(String token, long expirationSeconds) {
        BlacklistedToken entry = new BlacklistedToken();
        entry.setTokenHash(hash(token));
        entry.setExpiresAt(Instant.now().plusSeconds(expirationSeconds));
        blacklistedTokenRepository.save(entry);
    }

    public boolean isTokenInvalidated(String token) {
        return blacklistedTokenRepository.existsById(hash(token));
    }

    @Scheduled(fixedRate = 60 * 60 * 1000)
    @Transactional
    public void purgeExpiredTokens() {
        int removed = blacklistedTokenRepository.deleteAllExpired(Instant.now());
        if (removed > 0) {
            log.info("Purged {} expired blacklisted tokens", removed);
        }
    }

    private String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new BadRequestException("SHA-256 not available", e);
        }
    }
}