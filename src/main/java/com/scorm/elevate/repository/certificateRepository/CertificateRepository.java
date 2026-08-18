package com.scorm.elevate.repository.certificateRepository;

import com.scorm.elevate.entity.certificate.Certificate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CertificateRepository extends JpaRepository<Certificate, UUID> {
    List<Certificate> findAllByOrderByCreatedAtDesc();
    List<Certificate> findAllByLearnerIdOrderByCreatedAtDesc(UUID learnerId);
    List<Certificate> findAllByRecipientNameIgnoreCaseOrderByCreatedAtDesc(String recipientName);
    boolean existsByRecipientNameIgnoreCaseAndCourseNameIgnoreCaseAndIssueDate(String recipientName, String courseName, java.time.LocalDate issueDate);
    java.util.Optional<Certificate> findFirstByRecipientNameIgnoreCaseAndCourseNameIgnoreCaseAndIssueDateOrderByCreatedAtDesc(String recipientName, String courseName, java.time.LocalDate issueDate);
    java.util.Optional<Certificate> findFirstBySourceTypeAndSourceId(String sourceType, UUID sourceId);
    java.util.Optional<Certificate> findByCertificateNumber(String certificateNumber);
    boolean existsByCertificateNumber(String certificateNumber);
}
