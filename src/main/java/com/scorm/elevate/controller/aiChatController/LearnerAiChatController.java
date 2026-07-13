package com.scorm.elevate.controller.aiChatController;

import com.scorm.elevate.dtos.aiChat.ChatThreadListItemResponse;
import com.scorm.elevate.dtos.aiChat.ChatThreadMessageRequest;
import com.scorm.elevate.dtos.aiChat.ChatThreadResponse;
import com.scorm.elevate.enums.ChatAgentType;
import com.scorm.elevate.service.chatService.ChatConversationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/${api.version}/ai/learner")
public class LearnerAiChatController {

    private final ChatConversationService chatConversationService;

    @GetMapping("/threads")
    public ResponseEntity<List<ChatThreadListItemResponse>> listThreads(Principal principal) {
        return ResponseEntity.ok(chatConversationService.listThreads(principal.getName(), ChatAgentType.LEARNER_AGENT));
    }

    @GetMapping("/threads/{threadId}")
    public ResponseEntity<ChatThreadResponse> getThread(
            @PathVariable UUID threadId,
            Principal principal
    ) {
        return ResponseEntity.ok(chatConversationService.getThread(threadId, principal.getName(), ChatAgentType.LEARNER_AGENT));
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatThreadResponse> sendMessage(
            @RequestBody @Valid ChatThreadMessageRequest request,
            Principal principal
    ) {
        return ResponseEntity.ok(chatConversationService.sendMessage(principal.getName(), ChatAgentType.LEARNER_AGENT, request, null));
    }

    @PostMapping("/threads/{threadId}/messages")
    public ResponseEntity<ChatThreadResponse> sendMessageToThread(
            @PathVariable UUID threadId,
            @RequestBody @Valid ChatThreadMessageRequest request,
            Principal principal
    ) {
        return ResponseEntity.ok(chatConversationService.sendMessage(principal.getName(), ChatAgentType.LEARNER_AGENT, request, threadId));
    }

    @PatchMapping("/threads/{threadId}/archive")
    public ResponseEntity<ChatThreadResponse> archiveThread(
            @PathVariable UUID threadId,
            Principal principal
    ) {
        return ResponseEntity.ok(chatConversationService.archiveThread(threadId, principal.getName(), ChatAgentType.LEARNER_AGENT));
    }

    @DeleteMapping("/threads/{threadId}")
    public ResponseEntity<Void> deleteThread(
            @PathVariable UUID threadId,
            Principal principal
    ) {
        chatConversationService.deleteThread(threadId, principal.getName(), ChatAgentType.LEARNER_AGENT);
        return ResponseEntity.noContent().build();
    }
}
