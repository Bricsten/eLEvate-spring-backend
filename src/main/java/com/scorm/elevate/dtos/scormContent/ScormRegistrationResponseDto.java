package com.scorm.elevate.dtos.scormContent;
import java.time.Instant;
import java.util.UUID;

public record ScormRegistrationResponseDto(
        UUID id,
        UUID scormContentId,
        String packageTitle,
        Integer versionNumber,
        String issuedTo,
        Instant issuedAt
) { }