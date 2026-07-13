package com.scorm.elevate.dtos.aiChat;

import jakarta.validation.constraints.NotBlank;

public record ChatThreadMessageRequest(
        @NotBlank(message = "Message is required")
        String message,
        String contextType,
        String contextId,
        String contextTitle,
        String contextSummary
) {
}
