package com.scorm.elevate.repository.scormPackageFeaturesRepository;

import com.scorm.elevate.entity.scormPackageFeatures.ScormPackageFeatures;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ScormPackageFeaturesRepository extends JpaRepository<ScormPackageFeatures, UUID> {
}
