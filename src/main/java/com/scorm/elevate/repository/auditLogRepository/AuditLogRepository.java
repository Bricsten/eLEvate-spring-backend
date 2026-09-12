package com.scorm.elevate.repository.auditLogRepository;

import com.scorm.elevate.entity.auditLog.AuditLog;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {

	/** "What happened lately." */
	List<AuditLog> findAllByOrderByCreatedAtDesc(Limit limit);

	/** "What happened to this thing." */
	List<AuditLog> findByTargetTypeAndTargetIdOrderByCreatedAtDesc(String targetType, UUID targetId, Limit limit);

	List<AuditLog> findByActionOrderByCreatedAtDesc(String action, Limit limit);
}
