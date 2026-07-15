package com.scorm.elevate.repository.scormRegistrationRepository;
import com.scorm.elevate.entity.scormRegistration.ScormRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.UUID;

public interface ScormRegistrationRepository extends JpaRepository<ScormRegistration, UUID> {

    List<ScormRegistration> findAllByOrderByIssuedAtDesc();

    List<ScormRegistration> findByScormContentIdOrderByIssuedAtDesc(UUID scormContentId);
}