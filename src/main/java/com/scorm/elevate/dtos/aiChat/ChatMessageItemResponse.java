package com.scorm.elevate.dtos.aiChat;

import java.time.Instant;
import java.util.UUID;

public record ChatMessageItemResponse(
        UUID id,
        String role,
        String content,
        Instant timestamp
) {
}
