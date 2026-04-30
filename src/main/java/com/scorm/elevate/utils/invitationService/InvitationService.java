package com.scorm.elevate.utils.invitationService;
import com.scorm.elevate.config.emailTemplateConfig.EmailTemplateConfig;
import com.scorm.elevate.config.jwtConfig.JWTConfig;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.UserRole;
import com.scorm.elevate.repository.userRepository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class InvitationService {

	private final UserRepository      userRepository;
	private final JWTConfig           jwtConfig;
	private final EmailTemplateConfig emailConfigTemplate;
	
	@Value("${app.invitation.base-url}")
	private String invitationBaseUrl;
	
	@Value("${app.invitation.expiry-minutes:15}")
	private int invitationExpiryMinutes;
	
	@Transactional
	public void processInvitation(String email) {
		String  token     = jwtConfig.generateInvitationToken(email);
		String  inviteUrl = invitationBaseUrl + "?token=" + token;
		Instant expiry    = Instant.now().plus(Duration.ofMinutes(invitationExpiryMinutes));
		
		User user = User.builder()
				            .email(email)
				            .role(UserRole.STUDENT)
				            .invitationToken(token)
				            .invitationExpirationDate(expiry)
				            .build();
		
		userRepository.save(user);
		emailConfigTemplate.sendInvitationEmail(email, inviteUrl);
	}
}