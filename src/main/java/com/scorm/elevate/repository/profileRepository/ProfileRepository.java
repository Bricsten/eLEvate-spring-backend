package com.scorm.elevate.repository.profileRepository;

import com.scorm.elevate.entity.profile.Profile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ProfileRepository extends JpaRepository<Profile, UUID>,
		                                           JpaSpecificationExecutor<Profile> {
	
	Optional<Profile> findByEmail(String email);
	
	boolean existsByEmail(String email);
}