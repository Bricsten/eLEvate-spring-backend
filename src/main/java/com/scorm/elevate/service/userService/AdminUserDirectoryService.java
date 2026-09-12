package com.scorm.elevate.service.userService;

import com.scorm.elevate.config.emailTemplateConfig.EmailTemplateConfig;
import com.scorm.elevate.config.jwtConfig.JWTConfig;
import com.scorm.elevate.dtos.auth.AdminUserResponseDto;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.UserRole;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.userRepository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Managing accounts of every role, and the invitations that create them.
 *
 * <p>All of this was student-only. Listing showed students, blocking refused
 * anyone else, and deleting did too -- so promoting somebody to teacher made
 * them disappear from the page with no way to find them, change them back or
 * block them. Invitations had no lifecycle at all: once sent there was no way to
 * see whether it had been accepted, send it again, or cancel one addressed to a
 * typo.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUserDirectoryService {

	private final UserRepository userRepository;
	private final JWTConfig jwtConfig;
	private final EmailTemplateConfig emailConfigTemplate;
	private final com.scorm.elevate.service.auditService.AuditService auditService;

	@Value("${app.invitation.expiry-minutes:15}")
	private long invitationExpiryMinutes;

	@Value("${app.invitation.base-url}")
	private String invitationBaseUrl;

	/**
	 * Every account, newest first, optionally narrowed to one role.
	 *
	 * @param role null for all roles
	 */
	@Transactional(readOnly = true)
	public List<AdminUserResponseDto> listUsers(UserRole role) {
		List<User> users = role == null
				                   ? userRepository.findAll()
				                   : userRepository.findAllByRole(role);

		return users.stream()
				       .sorted(Comparator.comparing(
						       User::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())
				       ))
				       .map(this::toDto)
				       .toList();
	}

	/** Accounts created but never set up, however they were created, expired links included. */
	@Transactional(readOnly = true)
	public List<AdminUserResponseDto> listPendingInvitations() {
		return userRepository.findAll().stream()
				       .filter(this::isSetupPending)
				       .sorted(Comparator.comparing(
						       User::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())
				       ))
				       .map(this::toDto)
				       .toList();
	}

	/**
	 * Sends the setup link again, whichever way the account was created.
	 *
	 * <p>An invitation that went to spam or was deleted was a dead end: the
	 * account existed, so inviting the address again was refused as already
	 * registered, and there was no way to send another link.
	 *
	 * <p>There are two ways to arrive at an account nobody has set up yet. The
	 * invite flow stores an invitation token and mails an accept-invite link.
	 * Creating a user from the admin screen stores no token at all and mails a
	 * set-password link instead. Resending only knew about the first, so an
	 * admin-created account whose email failed to send was unrecoverable: it never
	 * appeared as pending, and resending refused it as "already set up".
	 */
	@Transactional
	public void resendInvitation(UUID userId) {
		User user = requireUser(userId);

		if (!isSetupPending(user)) {
			throw new BadRequestException("That account has already been set up, so there is nothing to resend.");
		}

		if (wasInvited(user)) {
			String token = jwtConfig.generateInvitationToken(user.getEmail());
			user.setInvitationToken(token);
			user.setInvitationExpirationDate(Instant.now().plus(Duration.ofMinutes(invitationExpiryMinutes)));
			userRepository.save(user);

			String inviteUrl = UriComponentsBuilder.fromUriString(invitationBaseUrl)
					                   .path("/auth/accept-invite")
					                   .queryParam("token", token)
					                   .toUriString();

			emailConfigTemplate.sendInvitationEmail(user.getEmail(), inviteUrl);
			log.info("Invitation resent to {}", user.getEmail());
			return;
		}

		emailConfigTemplate.sendSetPasswordEmail(
				user.getEmail(), user.getFirstName(), jwtConfig.generateAccountSetupToken(user.getEmail()));
		log.info("Set-password email resent to {}", user.getEmail());
	}

	/**
	 * Withdraws an invitation that has not been accepted.
	 *
	 * <p>An invitation sent to a mistyped address held that address forever:
	 * the pending account blocked a second invitation to the corrected one if it
	 * happened to collide, and nothing could clear it.
	 */
	@Transactional
	public void cancelInvitation(UUID userId) {
		User user = requireUser(userId);

		if (!isSetupPending(user)) {
			throw new BadRequestException("That account has already been set up, so its invitation cannot be cancelled.");
		}

		userRepository.delete(user);
		log.info("Invitation to {} cancelled", user.getEmail());
	}

	/**
	 * Blocks or unblocks any account.
	 *
	 * <p>Blocking refused anything that was not a student, so an administrator
	 * who promoted somebody could no longer suspend them.
	 */
	@Transactional
	public void setBlocked(UUID userId, boolean blocked) {
		User user = requireUser(userId);
		assertNotSelf(user, blocked ? "block" : "unblock");

		if (blocked && user.getRole() == UserRole.SUPER_ADMIN
				    && userRepository.countByRole(UserRole.SUPER_ADMIN) <= 1) {
			throw new BadRequestException(
					"This is the only super admin. Blocking them would leave nobody able to reach the platform's settings."
			);
		}

		user.setAccountBlocked(blocked);
		user.setAccountActive(!blocked);
		userRepository.save(user);
		log.info("Account {} {}", user.getEmail(), blocked ? "blocked" : "unblocked");
	}

	/** Deletes any account. This refused anything that was not a student. */
	@Transactional
	public void deleteUser(UUID userId) {
		User user = requireUser(userId);
		assertNotSelf(user, "delete");

		if (user.getRole() == UserRole.SUPER_ADMIN
				    && userRepository.countByRole(UserRole.SUPER_ADMIN) <= 1) {
			throw new BadRequestException(
					"This is the only super admin. Promote someone else before deleting this account."
			);
		}

		// Recorded before the row goes: afterwards there is nothing left to name,
		// and "whose account was this?" is the whole question.
		auditService.record(
				com.scorm.elevate.service.auditService.AuditService.USER_DELETED,
				"USER",
				user.getId(),
				user.getEmail(),
				user.getRole() == null ? null : user.getRole().name()
		);

		userRepository.delete(user);
		log.info("Account {} deleted", user.getEmail());
	}

	/**
	 * An administrator acting on their own account.
	 *
	 * <p>Blocking or deleting yourself signs you out permanently with nothing you
	 * can do about it, and the platform gives no other way back in.
	 */
	private void assertNotSelf(User target, String action) {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null
				    && target.getEmail() != null
				    && target.getEmail().equalsIgnoreCase(authentication.getName())) {
			throw new BadRequestException(
					"You cannot " + action + " your own account. Ask another administrator."
			);
		}
	}

	/**
	 * Created but never set up, however it was created.
	 *
	 * <p>This used to require an invitation token, which only invite-flow accounts
	 * carry, so accounts created from the admin screen were invisible on the
	 * "Waiting to accept" panel and could not be resent or cancelled.
	 */
	private boolean isSetupPending(User user) {
		return !user.isAccountVerified()
				       && (user.getPassword() == null || user.getPassword().isBlank());
	}

	/** Invite-flow accounts carry a stored invitation token; admin-created ones do not. */
	private boolean wasInvited(User user) {
		return user.getInvitationToken() != null && !user.getInvitationToken().isBlank();
	}

	private boolean isInvitationExpired(User user) {
		return isSetupPending(user)
				       && wasInvited(user)
				       && user.getInvitationExpirationDate() != null
				       && user.getInvitationExpirationDate().isBefore(Instant.now());
	}

	private User requireUser(UUID userId) {
		return userRepository.findById(userId)
				       .orElseThrow(() -> new NotFoundException("User not found with id: " + userId));
	}

	private AdminUserResponseDto toDto(User user) {
		boolean pending = isSetupPending(user);

		return new AdminUserResponseDto(
				user.getId(),
				user.getFirstName(),
				user.getLastName(),
				user.getEmail(),
				user.getRole(),
				user.getRole() == null ? null : user.getRole().describe(),
				user.isAccountVerified(),
				user.isAccountActive(),
				user.isAccountBlocked(),
				pending,
				isInvitationExpired(user),
				pending ? user.getInvitationExpirationDate() : null,
				user.getCreatedAt(),
				user.getUpdatedAt()
		);
	}
}
