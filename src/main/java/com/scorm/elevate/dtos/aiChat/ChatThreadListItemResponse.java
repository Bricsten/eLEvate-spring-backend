package com.scorm.elevate.dtos.aiChat;

import java.time.Instant;
import java.util.UUID;

public record ChatThreadListItemResponse(
        UUID id,
        String title,
        String agentType,
        String status,
        String contextId,
        String contextTitle,
        String lastMessagePreview,
        Instant lastMessageAt,
        int messageCount
) {
}
