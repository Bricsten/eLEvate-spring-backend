package com.scorm.elevate.config.jwtConfig;
import com.scorm.elevate.config.platformSettings.SettingKeys;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.service.platformSettingService.PlatformSettingService;
import org.springframework.context.annotation.Lazy;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;
@Component
@Slf4j
public class JWTConfig {

		/**
		 * Lazy to break the cycle: the settings service is reached through the
		 * repository layer, which is itself secured by tokens this class issues.
		 */
		private final PlatformSettingService platformSettingService;

		public JWTConfig(@Lazy PlatformSettingService platformSettingService) {
			this.platformSettingService = platformSettingService;
		}

		@Value("${jwt.secret-key}")
		private String jwtSecretKey;
		
		@Value("${jwt.access-token-expiration-ms}")
		private long accessTokenExpirationMs;
		
		@Value("${jwt.refresh-token-expiration-ms}")
		private long refreshTokenExpirationMs;
		
		@Value("${jwt.magic-link-expiration-ms}")
		private long magicLinkExpirationMs;
		
		private static final String ROLE_CLAIM      = "role";
		private static final String TOKEN_TYPE_CLAIM = "tokenType";
		private static final String ACCESS_TOKEN     = "ACCESS";
		private static final String REFRESH_TOKEN    = "REFRESH";
		private static final long PASSWORD_RESET_EXPIRATION = 1000 * 60 * 5L;
		
		private SecretKey getSigningKey() {
			byte[] keyBytes = jwtSecretKey.getBytes(StandardCharsets.UTF_8);
			if (keyBytes.length < 32) {
				throw new BadRequestException ("JWT secret key must be at least 32 characters long");
			}
			return Keys.hmacShaKeyFor(keyBytes);
		}

		public long getPasswordResetExpirationMs() {
			return PASSWORD_RESET_EXPIRATION;
		}
		
		/**
		 * Access-token lifetime, taken from the configured session timeout when an
		 * administrator has set one. Clamped so a mistyped value cannot issue
		 * tokens that never expire or expire instantly.
		 */
		public long resolveAccessTokenExpirationMs() {
			int configuredMinutes = platformSettingService.getInt(SettingKeys.SESSION_TIMEOUT, 0);
			if (configuredMinutes <= 0) {
				return accessTokenExpirationMs;
			}
			long clampedMinutes = Math.min(Math.max(configuredMinutes, 5), 24 * 60);
			return clampedMinutes * 60_000L;
		}

		public String generateAccessToken(String email, String role) {
			Instant now = Instant.now();
			return Jwts.builder()
					       .id(UUID.randomUUID().toString())
					       .subject(email)
					       .claim(ROLE_CLAIM, role)
					       .claim(TOKEN_TYPE_CLAIM, ACCESS_TOKEN)
					       .issuedAt(Date.from(now))
					       .expiration(Date.from(now.plusMillis(resolveAccessTokenExpirationMs())))
					       .signWith(getSigningKey())
					       .compact();
		}
		
		public String generateRefreshToken(String email) {
			Instant now = Instant.now();
			return Jwts.builder()
					       .id(UUID.randomUUID().toString())
					       .subject(email)
					       .claim(TOKEN_TYPE_CLAIM, REFRESH_TOKEN)
					       .issuedAt(Date.from(now))
					       .expiration(Date.from(now.plusMillis(refreshTokenExpirationMs)))
					       .signWith(getSigningKey())
					       .compact();
		}
		
		public Claims validateToken(String token) {
			return Jwts.parser()
					       .verifyWith(getSigningKey())
					       .build()
					       .parseSignedClaims(token)
					       .getPayload();
		}
		
		public long getAccessTokenExpirationSeconds() {
			// Cookie max-age must match the token's real lifetime, or the browser
			// would discard a still-valid token (or keep a dead one).
			return resolveAccessTokenExpirationMs() / 1000;
		}
		
		public long getRefreshTokenExpirationSeconds() {
			return refreshTokenExpirationMs / 1000;
		}
		
		public String generateMagicLinkToken(String email) {
			return Jwts.builder()
					       .subject(email)
					       .claim("type", "magic-link")
					       .issuedAt(new Date())
					       .expiration(new Date(System.currentTimeMillis() + magicLinkExpirationMs))
					       .signWith(getSigningKey())
					       .compact();
		}

		public boolean isAccountSetupToken(String token) {
			try {
				Claims claims = Jwts.parser()
						                .verifyWith(getSigningKey())
						                .build()
						                .parseSignedClaims(token)
						                .getPayload();
				
				return "ACCOUNT_SETUP".equals(claims.get("type", String.class));
			} catch (JwtException e) {
				return false;
			}
		}

		public String generateInvitationToken(String email) {
			return Jwts.builder()
					       .subject(email)
					       .claim("type", "INVITE")
					       .issuedAt(new Date())
					       .expiration(new Date(System.currentTimeMillis() + magicLinkExpirationMs))
					       .signWith(getSigningKey())
					       .compact();
		}

		public String generateAccountSetupToken(String email) {
			return Jwts.builder()
					       .subject(email)
					       .claim("type", "ACCOUNT_SETUP")
					       .issuedAt(new Date())
					       .expiration(new Date(System.currentTimeMillis() + magicLinkExpirationMs))
					       .signWith(getSigningKey())
					       .compact();
		}
		
		public String extractEmailFromToken(String token) {
			try {
				return Jwts.parser()
						       .verifyWith(getSigningKey())
						       .build()
						       .parseSignedClaims(token)
						       .getPayload()
						       .getSubject();
			} catch (JwtException e) {
				throw new BadRequestException("Invalid or expired token");
			}
		}
		public String generatePasswordResetToken(String email) {
			return Jwts.builder()
					       .subject(email)
					       .claim("type", "PASSWORD_RESET")
					       .issuedAt(new Date())
					       .expiration(new Date(System.currentTimeMillis() + PASSWORD_RESET_EXPIRATION))
					       .signWith(getSigningKey())
					       .compact();
		}

		public boolean isPasswordResetToken(String token) {
			try {
				Claims claims = Jwts.parser()
						                .verifyWith(getSigningKey())
						                .build()
						                .parseSignedClaims(token)
						                .getPayload();
				
				String type = claims.get("type", String.class);
				return "PASSWORD_RESET".equals(type);
			} catch (JwtException e) {
				return false;
			}
		}

		public String extractTokenType(String token) {
			try {
				Claims claims = Jwts.parser()
						.verifyWith(getSigningKey())
						.build()
						.parseSignedClaims(token)
						.getPayload();
				return claims.get(TOKEN_TYPE_CLAIM, String.class);
			} catch (JwtException e) {
				throw new BadRequestException("Invalid or expired token");
			}
		}

		public boolean isRefreshToken(String token) {
			try {
				return REFRESH_TOKEN.equals(extractTokenType(token));
			} catch (BadRequestException e) {
				return false;
			}
		}

		public Instant extractExpiration(String token) {
			Claims claims = validateToken(token);
			return claims.getExpiration().toInstant();
		}
		
}
