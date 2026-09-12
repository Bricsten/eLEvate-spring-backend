package com.scorm.elevate.service.auditService;

import com.scorm.elevate.dtos.audit.AuditEntryDto;
import com.scorm.elevate.entity.auditLog.AuditLog;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.repository.auditLogRepository.AuditLogRepository;
import com.scorm.elevate.repository.userRepository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Writing down who did what.
 *
 * <p>None of this was kept. A learner could lose access to a course they were
 * halfway through and nobody could say who had done it, when, or why — and the
 * same was true of a changed role, a withdrawn certificate and a deleted course.
 *
 * <p>Records what somebody chose to do, not what the software did in response:
 * a log that also carries every automatic consequence is one nobody reads, and
 * an unread log answers no questions either.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

	/** Enough to answer "what happened lately" without becoming an export. */
	private static final int MAX_LISTED = 200;

	public static final String COURSE_ACCESS_REVOKED   = "COURSE_ACCESS_REVOKED";
	public static final String COURSE_ACCESS_RESTORED  = "COURSE_ACCESS_RESTORED";
	public static final String PACKAGE_ACCESS_REVOKED  = "PACKAGE_ACCESS_REVOKED";
	public static final String PACKAGE_ACCESS_RESTORED = "PACKAGE_ACCESS_RESTORED";
	public static final String USER_ROLE_CHANGED       = "USER_ROLE_CHANGED";
	public static final String USER_DELETED            = "USER_DELETED";
	public static final String CERTIFICATE_REVOKED     = "CERTIFICATE_REVOKED";
	public static final String COURSE_DELETED          = "COURSE_DELETED";
	public static final String COURSE_DOWNLOAD_CHANGED = "COURSE_DOWNLOAD_CHANGED";
	public static final String QUIZ_ATTEMPTS_RESET     = "QUIZ_ATTEMPTS_RESET";
	public static final String EMAIL_FAILED            = "EMAIL_FAILED";

	private final AuditLogRepository auditLogRepository;
	private final UserRepository userRepository;

	/**
	 * Records an action by the signed-in user.
	 *
	 * <p>In its own transaction and never allowed to throw. Failing to write the
	 * record must not undo the thing it describes: an unlogged role change is a
	 * gap in the record, a rolled-back one is a support call.
	 */
	@Transactional(propagation = Propagation.REQUIRES_NEW)
	public void record(String action, String targetType, UUID targetId, String targetLabel, String detail) {
		try {
			User actor = currentUserOrNull();

			auditLogRepository.save(AuditLog.builder()
					.actorId(actor == null ? null : actor.getId())
					.actorEmail(actor == null ? "system" : actor.getEmail())
					.action(action)
					.targetType(targetType)
					.targetId(targetId)
					.targetLabel(truncate(targetLabel))
					.detail(detail)
					.build());
		} catch (RuntimeException failure) {
			log.error("Could not record audit entry {} on {} {}: {}", action, targetType, targetId, failure.getMessage());
		}
	}

	@Transactional(readOnly = true)
	public List<AuditEntryDto> recent() {
		return auditLogRepository.findAllByOrderByCreatedAtDesc(Limit.of(MAX_LISTED))
				       .stream()
				       .map(this::toDto)
				       .toList();
	}

	/** Everything recorded against one thing, for "why did this happen?". */
	@Transactional(readOnly = true)
	public List<AuditEntryDto> forTarget(String targetType, UUID targetId) {
		return auditLogRepository
				       .findByTargetTypeAndTargetIdOrderByCreatedAtDesc(targetType, targetId, Limit.of(MAX_LISTED))
				       .stream()
				       .map(this::toDto)
				       .toList();
	}

	private AuditEntryDto toDto(AuditLog entry) {
		return new AuditEntryDto(
				entry.getId(),
				entry.getActorEmail(),
				entry.getAction(),
				entry.getTargetType(),
				entry.getTargetId(),
				entry.getTargetLabel(),
				entry.getDetail(),
				entry.getCreatedAt()
		);
	}

	/** Null for anything the platform does on its own, such as a scheduled job. */
	private User currentUserOrNull() {
		var authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || authentication.getName() == null) {
			return null;
		}
		return userRepository.findByEmail(authentication.getName()).orElse(null);
	}

	private String truncate(String value) {
		if (value == null) return null;
		return value.length() <= 255 ? value : value.substring(0, 252) + "...";
	}
}
