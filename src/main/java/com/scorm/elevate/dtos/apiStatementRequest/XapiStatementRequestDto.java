package com.scorm.elevate.dtos.apiStatementRequest;
import java.util.UUID;
public record XapiStatementRequestDto(
        String verb,
        UUID scormContentId,
        Integer versionNumber,
        UUID registrationId,
        String actorIdentifier,
        Boolean completion,
        Double scoreScaled,
        String timestamp
) {}