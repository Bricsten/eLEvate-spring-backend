package com.scorm.elevate.dtos.aiChat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ChatThreadResponse(
        UUID id,
        String title,
        String agentType,
        String status,
        String contextType,
        String contextId,
        String contextTitle,
        String contextSummary,
        String lastMessagePreview,
        Instant lastMessageAt,
        List<ChatMessageItemResponse> messages
) {
}
