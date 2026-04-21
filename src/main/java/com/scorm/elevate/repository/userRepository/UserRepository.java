package com.scorm.elevate.repository.userRepository;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.enums.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
@Repository
public interface UserRepository extends JpaRepository< User, UUID> {
	Optional<User> findByEmail(String email);
	boolean existsByEmail(String email);
	List<User> findAllByRole( UserRole role);
	long countByRole(UserRole role);
	Optional<User> findByMagicLinkToken(String magicLinkToken);
	@Query("SELECT u.email FROM User u WHERE u.email IN :emails AND u.accountVerified = true")
	Set<String> findEmailsByEmailIn(@Param("emails") List<String> emails);
	@Query("""
	        SELECT u.email FROM User u
	        WHERE u.email IN :emails
	        AND (
	            u.accountVerified = true
	            OR (u.invitationToken IS NOT NULL AND u.invitationExpirationDate > :now)
	        )
	        """)
	Set<String> findActiveOrPendingEmails(
			@Param("emails") List<String> emails,
			@Param("now") Instant now
	);
}