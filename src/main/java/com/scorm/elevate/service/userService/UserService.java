package com.scorm.elevate.service.userService;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import com.scorm.elevate.config.emailTemplateConfig.EmailTemplateConfig;
import com.scorm.elevate.config.jwtConfig.JWTConfig;
import com.scorm.elevate.dtos.auth.*;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.UserRole;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.mappers.userMapper.UserMapper;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.utils.invitationService.InvitationService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class UserService {
		
		private final UserRepository              userRepository;
		private final BCryptPasswordEncoder       passwordEncoder;
		private final UserMapper                  userMapper;
		private final JWTConfig                   jwtConfig;
		private final EmailTemplateConfig         emailConfigTemplate;
		private final RedisTemplate<String, String> redisTemplate;
		private final FirebaseAuth                firebaseAuth;
		private final Executor                    fileUploadExecutor;
        private final InvitationService invitationService;


public UserService(
				UserRepository userRepository,
				BCryptPasswordEncoder passwordEncoder,
				UserMapper userMapper,
				JWTConfig jwtConfig,
				EmailTemplateConfig emailConfigTemplate,
				RedisTemplate<String, String> redisTemplate,
				FirebaseAuth firebaseAuth,
				InvitationService invitationService,
				@Qualifier("fileUploadExecutor") Executor fileUploadExecutor
		) {
			this.userRepository      = userRepository;
			this.passwordEncoder     = passwordEncoder;
			this.userMapper          = userMapper;
			this.jwtConfig           = jwtConfig;
			this.emailConfigTemplate = emailConfigTemplate;
			this.redisTemplate       = redisTemplate;
			this.firebaseAuth        = firebaseAuth;
			this.invitationService =  invitationService;
			this.fileUploadExecutor  = fileUploadExecutor;
		}
		
		private static final long   MAGIC_LINK_EXPIRY_MINUTES = 15;
		private static final int    MAX_FAILED_ATTEMPTS       = 5;
		private static final long   LOCK_DURATION_MINUTES     = 30;
		private static final String ACCESS_TOKEN_COOKIE       = "accessToken";
		private static final String REFRESH_TOKEN_COOKIE      = "refreshToken";
		
		@Value("${app.invitation.base-url}")
		private String invitationBaseUrl;
		
		@Value("${app.invitation.expiry-minutes:15}")
		private int invitationExpiryMinutes;
		
		@Value("${app.auth.cookies.secure:false}")
		private boolean authCookiesSecure;
		
	
		@Transactional
		public RegistrationResponseDto register(RegistrationRequestDto request) {
			if (userRepository.existsByEmail(request.email())) {
				throw new BadRequestException("Email already in use");
			}
			
			User user = userMapper.toEntity(request);
			user.setRole(UserRole.STUDENT);
			user.setAccountActive(false);
			user.setAccountVerified(false);
			userRepository.save(user);
			
			String setupToken = jwtConfig.generateAccountSetupToken(user.getEmail());
			String email      = user.getEmail();
			String firstName  = user.getFirstName();
			
			CompletableFuture.runAsync(
					() -> {
						try {
							emailConfigTemplate.sendSetPasswordEmail(email, firstName, setupToken);
							log.info("Setup email sent to: {}", email);
						} catch (Exception e) {
							log.error("Failed to send setup email to {}: {}", email, e.getMessage());
						}
					}, fileUploadExecutor
			);
			
			log.info("User registered successfully: {}", email);
			return userMapper.toRegistrationResponseDto(user);
		}

		public BulkInviteResultDto bulkInvite(InviteUsersViaEmailAddressDto dto) {
			List<String> emails = dto.emails().stream()
					                      .map(String::trim)
					                      .map(String::toLowerCase)
					                      .distinct()
					                      .toList();
			
			Set<String> existingEmails = userRepository.findActiveOrPendingEmails(emails, Instant.now());
			
			List<String> skipped = new ArrayList<>();
			List<String> failed  = new ArrayList<>();
			int          success = 0;
			
			for (String email : emails) {
				if (existingEmails.contains(email)) {
					log.debug("Skipping already-registered/pending email: {}", email);
					skipped.add(email);
					continue;
				}
				
				try {
					invitationService.processInvitation(email);
					log.info("Invitation dispatched → {}", email);
					success++;
					
					Thread.sleep(3000);  // TODO: remove Thread.sleep before production — Mailtrap free tier only, real SMTP has no limit
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
					log.warn("Bulk invite interrupted after {} successes", success);
					break;
				} catch (Exception ex) {
					log.error("Failed to invite {}: {}", email, ex.getMessage(), ex);
					failed.add(email);
				}
			}
			
			log.info("Bulk invite complete — requested: {}, sent: {}, skipped: {}, failed: {}",
					emails.size(), success, skipped.size(), failed.size());
			
			return new BulkInviteResultDto(
					emails.size(), success, skipped.size(), failed.size(), skipped, failed
			);
		}

		@Transactional
		public void createPassword(
				String token,
				CreatePasswordRequestDto dto,
				HttpServletResponse response
		) {
			if (isTokenInvalidated(token)) {
				throw new BadRequestException("Token has already been used");
			}
			
			if (!jwtConfig.isAccountSetupToken(token)) {
				throw new BadRequestException("Invalid or expired account setup token");
			}
			
			String email = jwtConfig.extractEmailFromToken(token);
			User   user  = findByEmail(email);
			
			if (!dto.password().equals(dto.confirmPassword())) {
				throw new BadRequestException("Passwords do not match");
			}
			
			user.setPassword(passwordEncoder.encode(dto.password()));
			user.setAccountActive(true);
			user.setAccountVerified(true);
			user.setFailedLoginAttempts(0);
			userRepository.save(user);
			
			invalidateToken(token, jwtConfig.getPasswordResetExpirationMs() / 1000);
			
			String accessToken  = jwtConfig.generateAccessToken(user.getEmail(), user.getRole().name());
			String refreshToken = jwtConfig.generateRefreshToken(user.getEmail());
			setTokenCookies(response, accessToken, refreshToken);
			
			log.info("Password created and tokens issued for: {}", user.getEmail());
		}
		
		@Transactional
		public LoginResponseDto login(LoginRequestDto request, HttpServletResponse response) {
			User user = findByEmail(request.email());
			
			if (user.getLockedUntil() != null && Instant.now().isBefore(user.getLockedUntil())) {
				throw new BadRequestException("Account is locked. Try again after " + user.getLockedUntil());
			}
			if (!user.isAccountVerified()) {
				throw new BadRequestException("Please verify your account before logging in");
			}
			if (user.isAccountBlocked()) {
				throw new BadRequestException("Your account has been blocked. Contact support");
			}
			if (!passwordEncoder.matches(request.password(), user.getPassword())) {
				handleFailedLogin(user);
				throw new BadRequestException("Invalid email or password");
			}
			
			user.setFailedLoginAttempts(0);
			user.setLockedUntil(null);
			user.setLastLoginAt(Instant.now());
			userRepository.save(user);
			
			String accessToken  = jwtConfig.generateAccessToken(
					user.getEmail(),
					user.getRole().name()
			);
			String refreshToken = jwtConfig.generateRefreshToken(user.getEmail());
			setTokenCookies(
					response,
					accessToken,
					refreshToken
			);
			
			log.info("User logged in: {}", user.getEmail());
			return new LoginResponseDto(
					user.getId(),
					user.getFirstName(),
					user.getLastName(),
					user.getEmail(),
					user.getRole(),
					user.isAccountVerified(),
					user.isAccountActive()
			);
		}
		
		public void logout(HttpServletRequest request, HttpServletResponse response) {
			clearTokenCookies(response);
			
			String accessToken = extractTokenFromCookie(request, ACCESS_TOKEN_COOKIE);
			if (accessToken != null) {
				long   expirySeconds = jwtConfig.getAccessTokenExpirationSeconds();
				String tokenToStore  = accessToken;
				
				CompletableFuture.runAsync(
						() -> {
							try {
								redisTemplate.opsForValue().set(
										"BLACKLIST:" + tokenToStore,
										"true",
										Duration.ofSeconds(expirySeconds)
								);
								log.info("Token blacklisted in Redis");
							} catch (Exception e) {
								log.error("Failed to blacklist token in Redis: {}", e.getMessage());
							}
						}, fileUploadExecutor
				);
			}
			
			log.info("User logged out successfully");
		}
		
		@Transactional
		public void sendMagicLink(MagicLinkRequestDto request) {
			User user = findByEmail(request.email());
			
			if (!user.isAccountVerified()) {
				throw new BadRequestException("Please verify your account first");
			}
			if (user.isAccountBlocked()) {
				throw new BadRequestException("Your account has been blocked. Contact support");
			}
			
			String token = jwtConfig.generateMagicLinkToken(user.getEmail());
			user.setMagicLinkToken(token);
			user.setMagicLinkExpirationDate(Instant.now().plus(Duration.ofMinutes(MAGIC_LINK_EXPIRY_MINUTES)));
			userRepository.save(user); // ← must complete before email fires
			
			String email     = user.getEmail();
			String firstName = user.getFirstName();
			
			CompletableFuture.runAsync(
					() -> {
						try {
							emailConfigTemplate.sendMagicLinkEmail(email, firstName, token);
							log.info("Magic link email sent to: {}", email);
						} catch (Exception e) {
							log.error("Failed to send magic link email to {}: {}", email, e.getMessage());
						}
					}, fileUploadExecutor
			);
			
			log.info("Magic link generated and saved for: {}", email);
		}
		
		@Transactional
		public LoginResponseDto verifyMagicLink(VerifyMagicLinkToken verifyMagicLinkToken,
		                                        HttpServletResponse response) {
			User user = userRepository.findByMagicLinkToken(verifyMagicLinkToken.token())
					            .orElseThrow(() -> new BadRequestException("Invalid or expired magic link"));
			
			if (Instant.now().isAfter(user.getMagicLinkExpirationDate())) {
				throw new BadRequestException("Magic link has expired. Please request a new one");
			}
			
			user.setMagicLinkToken(null);
			user.setMagicLinkExpirationDate(null);
			user.setLastLoginAt(Instant.now());
			userRepository.save(user);
			
			String accessToken  = jwtConfig.generateAccessToken(user.getEmail(), user.getRole().name());
			String refreshToken = jwtConfig.generateRefreshToken(user.getEmail());
			setTokenCookies(response, accessToken, refreshToken);
			
			log.info("Magic link login successful for: {}", user.getEmail());
			return new LoginResponseDto(
					user.getId(),
					user.getFirstName(),
					user.getLastName(),
					user.getEmail(),
					user.getRole(),
					user.isAccountVerified(),
					user.isAccountActive()
			);
		}
		
		@Transactional
		public void resendMagicLink(MagicLinkRequestDto request) {
			sendMagicLink(request);
			log.info("Magic link resent to: {}", request.email());
		}

		@Transactional
		public void forgotPassword(ForgotPasswordRequestDto request) {
			User user = userRepository.findByEmail(request.email())
					            .orElseThrow(() -> new NotFoundException("No account found with this email"));
			
			if (!user.isAccountVerified()) {
				throw new BadRequestException("Account is not verified. Please verify your account first");
			}
			
			String resetToken = jwtConfig.generatePasswordResetToken(user.getEmail());
			
			String email     = user.getEmail();
			String firstName = user.getFirstName();
			
			CompletableFuture.runAsync(
					() -> {
						try {
							emailConfigTemplate.sendPasswordResetEmail(email, firstName, resetToken);
							log.info("Password reset email sent to: {}", email);
						} catch (Exception e) {
							log.error("Failed to send password reset email to {}: {}", email, e.getMessage());
						}
					}, fileUploadExecutor
			);
			
			log.info("Password reset token generated for: {}", email);
		}

		@Transactional
		public void resetPassword(String token, ResetPasswordRequestDto request) {
			
			if (isTokenInvalidated(token)) {
				throw new BadRequestException("Token has already been used");
			}
			
			if (!jwtConfig.isPasswordResetToken(token)) {
				throw new BadRequestException("Invalid or expired password reset token");
			}
			
			String email = jwtConfig.extractEmailFromToken(token);
			User   user  = userRepository.findByEmail(email)
					               .orElseThrow(() -> new NotFoundException("User not found"));
			
			if (user.getPassword() != null &&
					    passwordEncoder.matches(request.newPassword(), user.getPassword())) {
				throw new BadRequestException("New password must be different from the old password");
			}
			
			if (!request.newPassword().equals(request.confirmPassword())) {
				throw new BadRequestException("Passwords do not match");
			}
			
			user.setPassword(passwordEncoder.encode(request.newPassword()));
			userRepository.save(user);
			
			invalidateToken(
					token,
					jwtConfig.getPasswordResetExpirationMs() / 1000
			);
			
			log.info("Password reset successfully for: {}", email);
		}
		
		@Transactional
		public LoginResponseDto loginWithGoogle(String idToken, HttpServletResponse response) {
			try {
				FirebaseToken firebaseToken = firebaseAuth.verifyIdToken(idToken);
				
				String email     = firebaseToken.getEmail();
				String firstName = extractFirstName(firebaseToken.getName());
				String lastName  = extractLastName(firebaseToken.getName());
				
				User user = userRepository.findByEmail(email)
						            .orElseGet(() -> createGoogleUser(email, firstName, lastName));
				
				user.setLastLoginAt(Instant.now());
				userRepository.save(user);
				
				String accessToken  = jwtConfig.generateAccessToken(user.getEmail(), user.getRole().name());
				String refreshToken = jwtConfig.generateRefreshToken(user.getEmail());
				setTokenCookies(response, accessToken, refreshToken);
				
				log.info("Google login successful for: {}", email);
				return new LoginResponseDto(
						user.getId(),
						user.getFirstName(),
						user.getLastName(),
						user.getEmail(),
						user.getRole(),
						user.isAccountVerified(),
						user.isAccountActive()
				);
			} catch (Exception e) {
				log.error("Google login failed: {}", e.getMessage());
				throw new BadRequestException("Invalid Google token: " + e.getMessage());
			}
		}
		
		@Transactional(readOnly = true)
		public List<StudentResponseDto> fetchAllStudents() {
			return userRepository.findAllByRole(UserRole.STUDENT)
					       .stream()
					       .map(userMapper::toStudentResponseDto)
					       .toList();
		}

		@Transactional(readOnly = true)
		public StudentResponseDto fetchStudentById(UUID id) {
			return userRepository.findById(id)
					       .filter(user -> user.getRole() == UserRole.STUDENT)
					       .map(userMapper::toStudentResponseDto)
					       .orElseThrow(() -> new NotFoundException("Student not found with id: " + id));
		}
		
		@Transactional
		public void deleteStudent(UUID studentId) {
			User user = userRepository.findById(studentId)
					            .orElseThrow(() -> new NotFoundException("Student not found with id: " + studentId));
			
			if (user.getRole() != UserRole.STUDENT) {
				throw new BadRequestException("User is not a student");
			}
			
			userRepository.delete(user);
			log.info("Student deleted: {}", studentId);
		}
		
		@Transactional(readOnly = true)
		public long countTotalStudents() {
			return userRepository.countByRole(UserRole.STUDENT);
		}
		
		@Transactional
		public void blockStudent(UUID studentId) {
			User student = userRepository.findById(studentId)
					               .orElseThrow(() -> new NotFoundException("Student not found with id: " + studentId));
			
			if (student.getRole() != UserRole.STUDENT)
				throw new BadRequestException("User is not a student");
			if (student.isAccountBlocked())
				throw new BadRequestException("Student account is already blocked");
			
			student.setAccountBlocked(true);
			student.setAccountActive(false);
			userRepository.save(student);
			log.info("Student blocked: {}", student.getEmail());
		}
		
		@Transactional
		public void unblockStudent(UUID studentId) {
			User student = userRepository.findById(studentId)
					               .orElseThrow(() -> new NotFoundException("Student not found with id: " + studentId));
			
			if (student.getRole() != UserRole.STUDENT)
				throw new BadRequestException("User is not a student");
			if (!student.isAccountBlocked())
				throw new BadRequestException("Student account is not blocked");
			
			student.setAccountBlocked(false);
			student.setAccountActive(true);
			userRepository.save(student);
			log.info("Student unblocked: {}", student.getEmail());
		}
		
		private User findByEmail(String email) {
			return userRepository.findByEmail(email)
					       .orElseThrow(() -> new NotFoundException("User not found with email: " + email));
		}
		
		private void handleFailedLogin(User user) {
			int attempts = user.getFailedLoginAttempts() + 1;
			user.setFailedLoginAttempts(attempts);
			if (attempts >= MAX_FAILED_ATTEMPTS) {
				user.setLockedUntil(Instant.now().plus(Duration.ofMinutes(LOCK_DURATION_MINUTES)));
				log.warn("Account locked after {} failed attempts: {}", attempts, user.getEmail());
			}
			userRepository.save(user);
		}
		
		private void processInvitation(String email) {
			String  token     = jwtConfig.generateInvitationToken(email);
			String  inviteUrl = buildInviteUrl(token);
			Instant expiry    = Instant.now().plus(Duration.ofMinutes(invitationExpiryMinutes));
			
			User user = User.builder()
					            .email(email)
					            .invitationToken(token)
					            .invitationExpirationDate(expiry)
					            .build();
			
			userRepository.save(user);
			emailConfigTemplate.sendInvitationEmail(email, inviteUrl);
		}
		
		private String buildInviteUrl(String token) {
			return UriComponentsBuilder.fromUriString(invitationBaseUrl)
					       .path("/auth/accept-invite")
					       .queryParam("token", token)
					       .toUriString();
		}
		
		private User buildPendingUser(String email, String token, Instant expiry) {
			User user = new User();
			user.setEmail(email);
			user.setRole(UserRole.STUDENT);
			user.setAccountActive(false);
			user.setAccountVerified(false);
			user.setAccountBlocked(false);
			user.setInvitationToken(token);
			user.setInvitationExpirationDate(expiry);
			return user;
		}
		
		private void setTokenCookies(HttpServletResponse response, String accessToken, String refreshToken) {
			Cookie accessCookie = new Cookie(ACCESS_TOKEN_COOKIE, accessToken);
			accessCookie.setHttpOnly(true);
			accessCookie.setSecure(authCookiesSecure);
			accessCookie.setPath("/");
			accessCookie.setMaxAge((int) jwtConfig.getAccessTokenExpirationSeconds());
			
			Cookie refreshCookie = new Cookie(REFRESH_TOKEN_COOKIE, refreshToken);
			refreshCookie.setHttpOnly(true);
			refreshCookie.setSecure(authCookiesSecure);
			refreshCookie.setPath("/");
			refreshCookie.setMaxAge((int) jwtConfig.getRefreshTokenExpirationSeconds());
			
			response.addCookie(accessCookie);
			response.addCookie(refreshCookie);
		}
		
		private void clearTokenCookies(HttpServletResponse response) {
			Cookie accessCookie = new Cookie(ACCESS_TOKEN_COOKIE, null);
			accessCookie.setHttpOnly(true);
			accessCookie.setSecure(authCookiesSecure);
			accessCookie.setPath("/");
			accessCookie.setMaxAge(0);
			accessCookie.setAttribute("SameSite", "Strict");
			
			Cookie refreshCookie = new Cookie(REFRESH_TOKEN_COOKIE, null);
			refreshCookie.setHttpOnly(true);
			refreshCookie.setSecure(authCookiesSecure);
			refreshCookie.setPath("/");
			refreshCookie.setMaxAge(0);
			refreshCookie.setAttribute("SameSite", "Strict");
			
			response.addCookie(accessCookie);
			response.addCookie(refreshCookie);
		}
		
		private String extractTokenFromCookie(HttpServletRequest request, String cookieName) {
			if (request.getCookies() == null) return null;
			for (Cookie cookie : request.getCookies()) {
				if (cookieName.equals(cookie.getName())) return cookie.getValue();
			}
			return null;
		}
		
		private String extractFirstName(String fullName) {
			if (fullName == null || fullName.isBlank()) return "Google";
			return fullName.trim().split(" ")[0];
		}
		
		private String extractLastName(String fullName) {
			if (fullName == null || fullName.isBlank()) return "User";
			String[] parts = fullName.trim().split(" ", 2);
			return parts.length > 1 ? parts[1] : "";
		}
		
		private User createGoogleUser(String email, String firstName, String lastName) {
			User user = new User();
			user.setEmail(email);
			user.setFirstName(firstName);
			user.setLastName(lastName != null ? lastName : "");
			user.setPassword("GOOGLE_AUTH_" + email);
			user.setRole(UserRole.STUDENT);
			user.setAccountVerified(true);
			user.setAccountActive(true);
			user.setAccountBlocked(false);
			user.setFailedLoginAttempts(0);
			log.info("New Google user created: {}", email);
			return userRepository.save(user);
		}

		private void invalidateToken(String token, long expirationSeconds) {
			try {
				redisTemplate.opsForValue().set(
						"BLACKLIST:" + token,
						"USED",
						expirationSeconds,
						TimeUnit.SECONDS
				);
			} catch (Exception e) {
				log.warn("Redis unavailable while invalidating token; continuing without blacklist: {}", e.getMessage());
			}
		}
		
		private boolean isTokenInvalidated(String token) {
			try {
				return Boolean.TRUE.equals(redisTemplate.hasKey("BLACKLIST:" + token));
			} catch (Exception e) {
				log.warn("Redis unavailable while checking token blacklist; treating token as not invalidated: {}", e.getMessage());
				return false;
			}
		}
		
		
}
