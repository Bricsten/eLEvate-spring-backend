package com.scorm.elevate.repository.lrsConfigurationRepository;

import com.scorm.elevate.entity.lrsConfiguration.LrsConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface LrsConfigurationRepository extends JpaRepository<LrsConfiguration, UUID> {

    Optional<LrsConfiguration> findFirstByOrderByCreatedAtAsc();
}
