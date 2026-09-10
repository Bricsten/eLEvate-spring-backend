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

	/** Accounts invited but never accepted, expired ones included. */
	@Transactional(readOnly = true)
	public List<AdminUserResponseDto> listPendingInvitations() {
		return userRepository.findAll().stream()
				       .filter(this::isInvitationPending)
				       .sorted(Comparator.comparing(
						       User::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())
				       ))
				       .map(this::toDto)
				       .toList();
	}

	/**
	 * Sends the invitation again with a fresh link.
	 *
	 * <p>An invitation that went to spam or was deleted was a dead end: the
	 * account existed, so inviting the address again was refused as already
	 * registered, and there was no way to send another link.
	 */
	@Transactional
	public void resendInvitation(UUID userId) {
		User user = requireUser(userId);

		if (!isInvitationPending(user)) {
			throw new BadRequestException("That account has already been set up, so there is nothing to resend.");
		}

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

		if (!isInvitationPending(user)) {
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

	/** Invited, never accepted: the token is still on file and no password was set. */
	private boolean isInvitationPending(User user) {
		return user.getInvitationToken() != null
				       && !user.getInvitationToken().isBlank()
				       && (user.getPassword() == null || user.getPassword().isBlank());
	}

	private boolean isInvitationExpired(User user) {
		return isInvitationPending(user)
				       && user.getInvitationExpirationDate() != null
				       && user.getInvitationExpirationDate().isBefore(Instant.now());
	}

	private User requireUser(UUID userId) {
		return userRepository.findById(userId)
				       .orElseThrow(() -> new NotFoundException("User not found with id: " + userId));
	}

	private AdminUserResponseDto toDto(User user) {
		boolean pending = isInvitationPending(user);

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
