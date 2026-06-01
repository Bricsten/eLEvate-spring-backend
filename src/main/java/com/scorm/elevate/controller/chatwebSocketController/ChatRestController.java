package com.scorm.elevate.controller.chatwebSocketController;
import com.scorm.elevate.dtos.chat.ChatRequest;
import com.scorm.elevate.dtos.chat.ChatResponse;
import com.scorm.elevate.service.aiChatService.AiChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/${api.version}/chat")
@RequiredArgsConstructor
public class ChatRestController {

private final AiChatService aiChatService;

@PostMapping
public ResponseEntity<ChatResponse> chat(
		@RequestBody @Valid ChatRequest request
) {
	return ResponseEntity.ok(aiChatService.chat(request.message()));
}
}