package com.scorm.elevate.dtos.apiStatementRequest;
import java.time.Instant;
import java.util.UUID;
public record XapiStatementQueryDto(
        UUID scormContentId,
        UUID registrationId,
        String verb,
        String actorIdentifier,
        Instant since,
        Instant until,
        int limit,
        int offset
) {}