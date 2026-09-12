package com.scorm.elevate.dtos.audit;

import java.time.Instant;
import java.util.UUID;

/** One recorded action, as the audit screen shows it. */
public record AuditEntryDto(
		UUID id,
		String actorEmail,
		String action,
		String targetType,
		UUID targetId,
		String targetLabel,
		String detail,
		Instant createdAt
) {}
