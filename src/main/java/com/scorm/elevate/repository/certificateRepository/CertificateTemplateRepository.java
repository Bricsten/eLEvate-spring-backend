package com.scorm.elevate.repository.certificateRepository;

import com.scorm.elevate.entity.certificate.CertificateTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CertificateTemplateRepository extends JpaRepository<CertificateTemplate, UUID> {
    Optional<CertificateTemplate> findByTemplateKey(String templateKey);
    List<CertificateTemplate> findAllByOrderByDisplayNameAsc();
    Optional<CertificateTemplate> findFirstByActiveTrueOrderByUpdatedAtDesc();
    Optional<CertificateTemplate> findFirstByOrderByUpdatedAtDesc();
}
