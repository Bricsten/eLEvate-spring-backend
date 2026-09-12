package com.scorm.elevate.service.userService;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;
import com.scorm.elevate.config.emailTemplateConfig.EmailTemplateConfig;
import com.scorm.elevate.config.jwtConfig.JWTConfig;
import com.scorm.elevate.dtos.auth.*;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.config.platformSettings.SettingKeys;
import com.scorm.elevate.enums.UserRole;
import com.scorm.elevate.service.passwordPolicyService.PasswordPolicyService;
import com.scorm.elevate.service.platformSettingService.PlatformSettingService;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.unAuthorizedException.UnAuthorizedException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.mappers.userMapper.UserMapper;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.dtos.backgroundJob.BulkInvitePayload;
import com.scorm.elevate.dtos.backgroundJob.JobAcceptedDto;
import com.scorm.elevate.entity.backgroundJob.BackgroundJob;
import com.scorm.elevate.enums.JobType;
import com.scorm.elevate.service.backgroundJobService.BackgroundJobService;
import com.scorm.elevate.service.backgroundJobService.JobProgressReporter;
import com.scorm.elevate.service.tokenBlacklistService.TokenBlacklistService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scorm.elevate.utils.invitationService.InvitationService;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;

@Slf4j
@Service
public class UserService {
		
		private final UserRepository              userRepository;
		private final BCryptPasswordEncoder       passwordEncoder;
		private final UserMapper                  userMapper;
		private final JWTConfig                   jwtConfig;
		private final EmailTemplateConfig         emailConfigTemplate;
	    private final TokenBlacklistService tokenBlacklistService;
	    private final FirebaseAuth                firebaseAuth;
		private final Executor                    fileUploadExecutor;
        private final InvitationService invitationService;
		private final PlatformSettingService platformSettingService;
		private final PasswordPolicyService passwordPolicyService;
		private final BackgroundJobService backgroundJobService;
		private final ObjectMapper objectMapper;
		private final com.scorm.elevate.service.auditService.AuditService auditService;


public UserService(
				UserRepository userRepository,
				BCryptPasswordEncoder passwordEncoder,
				UserMapper userMapper,
				JWTConfig jwtConfig,
				EmailTemplateConfig emailConfigTemplate,
				TokenBlacklistService tokenBlacklistService,
				FirebaseAuth firebaseAuth,
				InvitationService invitationService,
				PlatformSettingService platformSettingService,
				PasswordPolicyService passwordPolicyService,
				BackgroundJobService backgroundJobService,
				ObjectMapper objectMapper,
				@Qualifier("fileUploadExecutor") Executor fileUploadExecutor,
				com.scorm.elevate.service.auditService.AuditService auditService
		) {
			this.userRepository      = userRepository;
			this.passwordEncoder     = passwordEncoder;
			this.userMapper          = userMapper;
			this.jwtConfig           = jwtConfig;
			this.emailConfigTemplate = emailConfigTemplate;
			this.tokenBlacklistService = tokenBlacklistService;
			this.firebaseAuth        = firebaseAuth;
			this.invitationService =  invitationService;
			this.fileUploadExecutor  = fileUploadExecutor;
			this.platformSettingService = platformSettingService;
			this.passwordPolicyService  = passwordPolicyService;
			this.backgroundJobService   = backgroundJobService;
			this.objectMapper           = objectMapper;
			this.auditService           = auditService;
		}
		
		/**
		 * Gap between invitation sends.
		 *
		 * <p>The mail provider allows two requests a second. This was three seconds,
		 * which is six times slower than required and put any real list past the
		 * browser's timeout.
		 */
		private static final long   INVITE_PACING_MILLIS      = 600;

		private static final long   MAGIC_LINK_EXPIRY_MINUTES = 15;
		// Defaults, used until an administrator sets these on the settings screen.
		private static final int    MAX_FAILED_ATTEMPTS       = 5;
		private static final long   LOCK_DURATION_MINUTES     = 30;
		private static final String ACCESS_TOKEN_COOKIE       = "accessToken";
		private static final String REFRESH_TOKEN_COOKIE      = "refreshToken";
		
		@Value("${app.invitation.base-url}")
		private String invitationBaseUrl;
		
		@Value("${app.invitation.expiry-minutes:15}")
		private int invitationExpiryMinutes;

		@Transactional
		public RegistrationResponseDto register(RegistrationRequestDto request) {
			if (!platformSettingService.getBoolean(SettingKeys.ALLOW_SELF_REGISTRATION, true)) {
				throw new BadRequestException(
						"Self-registration is disabled. Please ask an administrator for an invitation."
				);
			}

			// Self-signup always produces a learner regardless of what was posted:
			// this endpoint is public, so honouring a submitted role would let
			// anyone create themselves an administrator.
			return createAccount(request, UserRole.STUDENT);
		}

		/**
		 * Creates an account in a chosen role, for an administrator.
		 *
		 * <p>The admin UI previously called {@link #register}, which is the public
		 * self-signup route: it forced STUDENT no matter which role was selected,
		 * so choosing Teacher silently produced a learner. It is also gated on the
		 * self-registration setting, so turning that off broke admin user creation
		 * and showed the administrator "ask an administrator for an invitation".
		 */
		@Transactional
		public RegistrationResponseDto createUserAsAdmin(RegistrationRequestDto request) {
			UserRole role = request.role() == null ? UserRole.STUDENT : request.role();

			if (!role.isFunctional()) {
				throw new BadRequestException(
						"The " + role.name() + " role carries no permissions on this platform, so an account "
								+ "created with it would not be able to do anything. Choose one of: "
								+ UserRole.assignable()
						);
			}

			return createAccount(request, role);
		}

		private RegistrationResponseDto createAccount(RegistrationRequestDto request, UserRole role) {
			if (userRepository.existsByEmail(request.email())) {
				throw new BadRequestException("Email already in use");
			}

			User user = userMapper.toEntity(request);
			user.setRole(role);
			user.setAccountActive(false);
			user.setAccountVerified(false);

			String refreshToken = jwtConfig.generateRefreshToken(user.getEmail());
			user.setRefreshToken(refreshToken);
			user.setRefreshTokenExpirationDate(
					Instant.now().plusSeconds(jwtConfig.getRefreshTokenExpirationSeconds()));

			userRepository.save(user);

			String setupToken = jwtConfig.generateAccountSetupToken(user.getEmail());
			String email      = user.getEmail();
			String firstName  = user.getFirstName();

			// Send synchronously so the caller (and the admin UI) knows whether the setup email
			// actually went out, instead of always reporting success on a fire-and-forget send.
			boolean emailSent = false;
			String  emailError = null;
			try {
				emailConfigTemplate.sendSetPasswordEmail(email, firstName, setupToken);
				emailSent = true;
				log.info("Setup email sent to: {}", email);
			} catch (Exception e) {
				emailError = e.getMessage();
				log.error("Failed to send setup email to {}: {}", email, e.getMessage());
			}

			log.info("User registered successfully: {} (setup email sent: {})", email, emailSent);

			RegistrationResponseDto base = userMapper.toRegistrationResponseDto(user);
			return new RegistrationResponseDto(
					base.id(), base.firstName(), base.lastName(), base.email(), base.role(),
					base.accountVerified(), base.accountActive(), base.createdAt(),
					emailSent, emailError
			);
		}

		/**
		 * Queues an invitation run and returns immediately.
		 *
		 * <p>This used to send inside the request with a three second pause between
		 * addresses. Twenty invitations took a minute, the browser gave up at sixty
		 * seconds, and the administrator was told it had failed while the server
		 * carried on sending -- so invitations both "did not work" and arrived.
		 */
		public JobAcceptedDto bulkInvite(InviteUsersViaEmailAddressDto dto) {
			List<String> emails = dto.emails().stream()
					                      .map(String::trim)
					                      .map(String::toLowerCase)
					                      .filter(email -> !email.isEmpty())
					                      .distinct()
					                      .toList();

			if (emails.isEmpty()) {
				throw new BadRequestException("Enter at least one email address to invite.");
			}

			String payload;
			try {
				payload = objectMapper.writeValueAsString(new BulkInvitePayload(emails));
			} catch (Exception serialisation) {
				throw new BadRequestException("Those addresses could not be queued for invitation.");
			}

			String label = emails.size() == 1
					               ? "Invitation to " + emails.get(0)
					               : "Invitations to " + emails.size() + " people";

			BackgroundJob job = backgroundJobService.enqueue(JobType.BULK_INVITE, currentUserId(), label, payload);

			return new JobAcceptedDto(job.getId(), job.getStatus(), "/api/v1/jobs/" + job.getId());
		}

		/** The administrator who queued the run, so the tray shows it to them. */
		private UUID currentUserId() {
			var authentication = org.springframework.security.core.context.SecurityContextHolder
					                     .getContext().getAuthentication();
			if (authentication == null || authentication.getName() == null) {
				throw new UnAuthorizedException("No authenticated user.");
			}
			return userRepository.findByEmail(authentication.getName())
					       .map(User::getId)
					       .orElseThrow(() -> new NotFoundException("Authenticated user not found."));
		}

		/**
		 * Works through a batch of addresses, pacing to the mail provider's limit.
		 *
		 * <p>Called by the queue worker, never by a request: the pause between sends
		 * means any real list outlives the browser's timeout.
		 */
		public BulkInviteResultDto runBulkInvite(List<String> requested, JobProgressReporter progress) {
			List<String> emails = requested.stream()
					                      .map(String::trim)
					                      .map(String::toLowerCase)
					                      .filter(email -> !email.isEmpty())
					                      .distinct()
					                      .toList();

			Set<String> existingEmails = userRepository.findActiveOrPendingEmails(emails, Instant.now());

			List<String> skipped = new ArrayList<>();
			List<String> failed  = new ArrayList<>();
			int          success = 0;
			int          done    = 0;

			for (String email : emails) {
				done++;
				// Held below 100 so the tray only shows complete when the job is.
				progress.report(
						Math.min(99, (int) Math.round((done * 100.0) / Math.max(1, emails.size()))),
						"Inviting " + email
				);

				if (existingEmails.contains(email)) {
					log.debug("Skipping already-registered/pending email: {}", email);
					skipped.add(email);
					continue;
				}

				try {
					invitationService.processInvitation(email);
					log.info("Invitation dispatched -> {}", email);
					success++;
				} catch (Exception ex) {
					// One bad address must not cost the rest of the batch.
					log.error("Failed to invite {}: {}", email, ex.getMessage(), ex);
					failed.add(email);
					continue;
				}

				try {
					Thread.sleep(INVITE_PACING_MILLIS);
				} catch (InterruptedException interrupted) {
					Thread.currentThread().interrupt();
					log.warn("Bulk invite interrupted after {} successes", success);
					break;
				}
			}

			log.info("Bulk invite complete - requested: {}, sent: {}, skipped: {}, failed: {}",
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
			if (tokenBlacklistService.isTokenInvalidated(token)) {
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

			passwordPolicyService.validate(dto.password());
			user.setPassword(passwordEncoder.encode(dto.password()));
			user.setAccountActive(true);
			user.setAccountVerified(true);
			user.setFailedLoginAttempts(0);

			String accessToken  = jwtConfig.generateAccessToken(user.getEmail(), user.getRole().name());
			String refreshToken = jwtConfig.generateRefreshToken(user.getEmail());

			user.setAccessToken(accessToken);
			user.setRefreshToken(refreshToken);
			user.setAccessTokenExpirationDate(Instant.now().plusSeconds(jwtConfig.getAccessTokenExpirationSeconds()));
			user.setRefreshTokenExpirationDate(Instant.now().plusSeconds(jwtConfig.getRefreshTokenExpirationSeconds()));

			userRepository.save(user);

			tokenBlacklistService.invalidateToken(token, jwtConfig.getPasswordResetExpirationMs() / 1000);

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
			
			String accessToken  = jwtConfig.generateAccessToken(user.getEmail(),user.getRole().name());
			String refreshToken = jwtConfig.generateRefreshToken(user.getEmail());
			Instant accessTokenExpiresAt = Instant.now().plusSeconds(jwtConfig.getAccessTokenExpirationSeconds());
			Instant refreshTokenExpiresAt = Instant.now().plusSeconds(jwtConfig.getRefreshTokenExpirationSeconds());

			user.setFailedLoginAttempts(0);
			user.setLockedUntil(null);
			user.setLastLoginAt(Instant.now());
			user.setAccessToken(accessToken);
			user.setRefreshToken(refreshToken);
			user.setAccessTokenExpirationDate(accessTokenExpiresAt);
			user.setRefreshTokenExpirationDate(refreshTokenExpiresAt);
			userRepository.save(user);

			setTokenCookies(response, accessToken, refreshToken);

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

		@Transactional
		/**
		 * Every failure here is an authentication failure, so all of them answer
		 * 401. They previously answered 400, which split the endpoint's contract:
		 * a missing token gave 401 while a stale one gave 400, and a client that
		 * keys its sign-in handling off 401 -- as browsers and our own API client
		 * do -- could not tell that it simply needed to sign in again.
		 */
		public RefreshTokenResponseDto refreshToken(
				RefreshTokenRequestDto request,
				HttpServletResponse response
		) {
			String presentedRefreshToken = request.refreshToken();

			if (tokenBlacklistService.isTokenInvalidated(presentedRefreshToken)) {
				throw new UnAuthorizedException("Refresh token has been revoked. Please log in again.");
			}

			Claims claims;
			try {
				claims = jwtConfig.validateToken(presentedRefreshToken);
			} catch (JwtException e) {
				throw new UnAuthorizedException("Invalid or expired refresh token.");
			}

			if (!jwtConfig.isRefreshToken(presentedRefreshToken)) {
				throw new UnAuthorizedException("Invalid refresh token.");
			}

			String email = claims.getSubject();
			User user = findByEmail(email);

			if (user.isAccountBlocked()) {
				throw new UnAuthorizedException("Your account has been blocked. Contact support");
			}

			if (!presentedRefreshToken.equals(user.getRefreshToken())) {
				log.warn(
						"Refresh token mismatch for {}. Stored jti suffix: {}, Presented jti suffix: {}",
						user.getEmail(),
						user.getRefreshToken() != null && user.getRefreshToken().length() > 20
								? user.getRefreshToken().substring(user.getRefreshToken().length() - 20) : user.getRefreshToken(),
						presentedRefreshToken.length() > 20
								? presentedRefreshToken.substring(presentedRefreshToken.length() - 20) : presentedRefreshToken
				);
				throw new UnAuthorizedException("Refresh token has been revoked. Please log in again.");
			}

			if (user.getRefreshTokenExpirationDate() == null
					|| user.getRefreshTokenExpirationDate().isBefore(Instant.now())) {
				throw new UnAuthorizedException("Refresh token has expired. Please log in again.");
			}

			String newAccessToken = jwtConfig.generateAccessToken(user.getEmail(), user.getRole().name());
			String newRefreshToken = jwtConfig.generateRefreshToken(user.getEmail());

			Instant accessTokenExpiresAt = Instant.now().plusMillis(jwtConfig.getAccessTokenExpirationSeconds() * 1000);
			Instant refreshTokenExpiresAt = Instant.now().plusMillis(jwtConfig.getRefreshTokenExpirationSeconds() * 1000);

			long remainingTtlSeconds = Math.max(
					1,
					Instant.now().until(jwtConfig.extractExpiration(presentedRefreshToken), ChronoUnit.SECONDS)
			);
			tokenBlacklistService.invalidateToken(presentedRefreshToken, remainingTtlSeconds);

			user.setAccessToken(newAccessToken);
			user.setRefreshToken(newRefreshToken);
			user.setAccessTokenExpirationDate(accessTokenExpiresAt);
			user.setRefreshTokenExpirationDate(refreshTokenExpiresAt);
			userRepository.save(user);

			setTokenCookies(response, newAccessToken, newRefreshToken);

			log.info("Access token refreshed for: {}", user.getEmail());

			return new RefreshTokenResponseDto(
					newAccessToken,
					newRefreshToken,
					accessTokenExpiresAt,
					refreshTokenExpiresAt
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
								tokenBlacklistService.invalidateToken(tokenToStore, expirySeconds);
								log.info("Token blacklisted");
							} catch (Exception e) {
								log.error("Failed to blacklist token: {}", e.getMessage());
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
		public LoginResponseDto verifyMagicLink(
				VerifyMagicLinkToken verifyMagicLinkToken,
				HttpServletResponse response
		) {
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
			
			if (tokenBlacklistService.isTokenInvalidated(token)) {
				throw new BadRequestException("Token has already been used");
			}
			
			if (!jwtConfig.isPasswordResetToken(token)) {
				throw new BadRequestException("Invalid or expired password reset token");
			}
			
			String email = jwtConfig.extractEmailFromToken(token);
			User   user  = userRepository.findByEmail(email)
					               .orElseThrow(() -> new NotFoundException("User not found"));
			
			if (user.getPassword() != null && passwordEncoder.matches(request.newPassword(), user.getPassword())) {
				throw new BadRequestException("New password must be different from the old password");
			}
			
			if (!request.newPassword().equals(request.confirmPassword())) {
				throw new BadRequestException("Passwords do not match");
			}
			
			passwordPolicyService.validate(request.newPassword());
			user.setPassword(passwordEncoder.encode(request.newPassword()));
			userRepository.save(user);
			
			tokenBlacklistService.invalidateToken(
					token,
					jwtConfig.getPasswordResetExpirationMs() / 1000
			);
			
			log.info("Password reset successfully for: {}", email);
		}
		
		@Transactional
		public void changePassword(String email, ChangePasswordRequestDto request) {
			if (!request.newPassword().equals(request.confirmNewPassword())) {
				throw new BadRequestException("New password and confirmation do not match");
			}

			User user = findByEmail(email);

			if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
				throw new BadRequestException("Current password is incorrect");
			}

			if (passwordEncoder.matches(request.newPassword(), user.getPassword())) {
				throw new BadRequestException("New password must be different from the current password");
			}

			passwordPolicyService.validate(request.newPassword());
			user.setPassword(passwordEncoder.encode(request.newPassword()));
			userRepository.save(user);

			log.info("Password changed for: {}", email);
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
		
		/**
		 * Moves an account to a different role.
		 *
		 * <p>An account created as a student stayed one for good, so promoting
		 * somebody to teacher meant deleting them and inviting them again under a
		 * different address -- losing their history with them.
		 *
		 * <p>Only roles that carry permissions may be given: assigning one of the
		 * inert values would leave the person able to sign in and do nothing, with
		 * no explanation available to them or to the administrator who did it.
		 */
		@Transactional
		public void changeUserRole(UUID userId, UserRole role) {
			if (role == null || !role.isFunctional()) {
				throw new BadRequestException(
						"That role grants no access on this platform. Choose one of the roles offered."
				);
			}

			User user = userRepository.findById(userId)
					            .orElseThrow(() -> new NotFoundException("User not found with id: " + userId));

			UserRole current = user.getRole();
			if (current == role) {
				return;
			}

			// Demoting yourself takes away the page you are standing on, and nothing
			// on the platform gives it back.
			var authentication = org.springframework.security.core.context.SecurityContextHolder
					                     .getContext().getAuthentication();
			if (authentication != null
					    && user.getEmail() != null
					    && user.getEmail().equalsIgnoreCase(authentication.getName())) {
				throw new BadRequestException(
						"You cannot change your own role. Ask another administrator."
				);
			}

			// Removing the last super admin locks everyone out of the settings that
			// only a super admin can reach, and nothing else can undo it.
			if (current == UserRole.SUPER_ADMIN
					    && userRepository.countByRole(UserRole.SUPER_ADMIN) <= 1) {
				throw new BadRequestException(
						"This is the only super admin. Promote someone else first, or you will lock the platform's settings away."
				);
			}

			user.setRole(role);
			userRepository.save(user);

			// Promoting somebody to administrator is the single most consequential
			// thing anyone can do here, and it was recorded nowhere.
			auditService.record(
					com.scorm.elevate.service.auditService.AuditService.USER_ROLE_CHANGED,
					"USER",
					user.getId(),
					user.getEmail(),
					current + " to " + role
			);

			log.info("Role for {} changed from {} to {}", user.getEmail(), current, role);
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
			int maxAttempts = Math.max(
					1,
					platformSettingService.getInt(SettingKeys.FAILED_LOGIN_ATTEMPTS, MAX_FAILED_ATTEMPTS)
			);
			long lockMinutes = Math.max(
					1,
					platformSettingService.getInt(SettingKeys.LOCKOUT_DURATION, (int) LOCK_DURATION_MINUTES)
			);

			int attempts = user.getFailedLoginAttempts() + 1;
			user.setFailedLoginAttempts(attempts);
			if (attempts >= maxAttempts) {
				user.setLockedUntil(Instant.now().plus(Duration.ofMinutes(lockMinutes)));
				log.warn("Account locked for {} minutes after {} failed attempts: {}",
						lockMinutes, attempts, user.getEmail());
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
			accessCookie.setSecure(true);
			accessCookie.setPath("/");
			accessCookie.setMaxAge((int) jwtConfig.getAccessTokenExpirationSeconds());
			
			Cookie refreshCookie = new Cookie(REFRESH_TOKEN_COOKIE, refreshToken);
			refreshCookie.setHttpOnly(true);
			refreshCookie.setSecure(true);
			refreshCookie.setPath("/");
			refreshCookie.setMaxAge((int) jwtConfig.getRefreshTokenExpirationSeconds());
			
			response.addCookie(accessCookie);
			response.addCookie(refreshCookie);
		}
		
		private void clearTokenCookies(HttpServletResponse response) {
			Cookie accessCookie = new Cookie(ACCESS_TOKEN_COOKIE, null);
			accessCookie.setHttpOnly(true);
			accessCookie.setSecure(true);
			accessCookie.setPath("/");
			accessCookie.setMaxAge(0);
			accessCookie.setAttribute("SameSite", "Strict");
			
			Cookie refreshCookie = new Cookie(REFRESH_TOKEN_COOKIE, null);
			refreshCookie.setHttpOnly(true);
			refreshCookie.setSecure(true);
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
}