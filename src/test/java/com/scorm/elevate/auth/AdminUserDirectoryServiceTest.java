package com.scorm.elevate.auth;

import com.scorm.elevate.config.emailTemplateConfig.EmailTemplateConfig;
import com.scorm.elevate.config.jwtConfig.JWTConfig;
import com.scorm.elevate.dtos.auth.AdminUserResponseDto;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.UserRole;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.userService.AdminUserDirectoryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * There are two ways to end up with an account nobody has set up: the invite
 * flow, which stores an invitation token, and admin user creation, which stores
 * none and mails a set-password link instead. Recovery has to cover both --
 * admin-created accounts whose setup email failed were previously invisible and
 * unrecoverable.
 */
class AdminUserDirectoryServiceTest {

	private UserRepository userRepository;
	private JWTConfig jwtConfig;
	private EmailTemplateConfig emailTemplateConfig;
	private AdminUserDirectoryService service;

	private static User user(String email, String invitationToken, String password) {
		User user = new User();
		user.setId(UUID.randomUUID());
		user.setEmail(email);
		user.setFirstName("Kratos");
		user.setRole(UserRole.STUDENT);
		user.setInvitationToken(invitationToken);
		user.setPassword(password);
		user.setAccountVerified(password != null);
		return user;
	}

	@BeforeEach
	void setUp() {
		userRepository = mock(UserRepository.class);
		jwtConfig = mock(JWTConfig.class);
		emailTemplateConfig = mock(EmailTemplateConfig.class);

		// Mocked: these tests are about the directory's own rules -- the last
		// super admin, acting on your own account -- not the audit entry that
		// deleting somebody writes.
		service = new AdminUserDirectoryService(
				userRepository, jwtConfig, emailTemplateConfig,
				mock(com.scorm.elevate.service.auditService.AuditService.class)
		);
		ReflectionTestUtils.setField(service, "invitationExpiryMinutes", 15L);
		ReflectionTestUtils.setField(service, "invitationBaseUrl", "https://elevate.test");

		when(jwtConfig.generateInvitationToken(anyString())).thenReturn("fresh-invitation-token");
		when(jwtConfig.generateAccountSetupToken(anyString())).thenReturn("fresh-setup-token");
	}

	private void stubFind(User user) {
		when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
	}

	@Test
	void adminCreatedAccountAwaitingSetupIsListedAsPending() {
		User adminCreated = user("kratos@example.com", null, null);
		User settledUp    = user("done@example.com", null, "hashed");
		when(userRepository.findAll()).thenReturn(List.of(adminCreated, settledUp));

		List<AdminUserResponseDto> pending = service.listPendingInvitations();

		assertThat(pending).extracting(AdminUserResponseDto::email).containsExactly("kratos@example.com");
	}

	@Test
	void resendingForAnAdminCreatedAccountSendsTheSetPasswordEmail() {
		User adminCreated = user("kratos@example.com", null, null);
		stubFind(adminCreated);

		service.resendInvitation(adminCreated.getId());

		verify(emailTemplateConfig).sendSetPasswordEmail("kratos@example.com", "Kratos", "fresh-setup-token");
		verify(emailTemplateConfig, never()).sendInvitationEmail(anyString(), anyString());
	}

	@Test
	void resendingForAnInvitedAccountStillSendsTheInvitationWithAFreshToken() {
		User invited = user("invited@example.com", "stale-token", null);
		stubFind(invited);

		service.resendInvitation(invited.getId());

		assertThat(invited.getInvitationToken()).isEqualTo("fresh-invitation-token");
		verify(emailTemplateConfig).sendInvitationEmail(anyString(), anyString());
		verify(emailTemplateConfig, never()).sendSetPasswordEmail(anyString(), anyString(), anyString());
	}

	@Test
	void resendingForAnAccountThatIsAlreadySetUpIsRefused() {
		User settledUp = user("done@example.com", null, "hashed");
		stubFind(settledUp);

		assertThatThrownBy(() -> service.resendInvitation(settledUp.getId()))
				.isInstanceOf(BadRequestException.class)
				.hasMessageContaining("already been set up");
	}
}
