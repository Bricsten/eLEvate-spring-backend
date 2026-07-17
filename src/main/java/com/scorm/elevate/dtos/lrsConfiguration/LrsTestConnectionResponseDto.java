package com.scorm.elevate.dtos.lrsConfiguration;

import java.time.Instant;

public record LrsTestConnectionResponseDto(
        boolean success,
        int statusCode,
        String message,
        Instant testedAt
) {}
