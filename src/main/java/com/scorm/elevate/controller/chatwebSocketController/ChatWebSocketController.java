package com.scorm.elevate.controller.chatwebSocketController;
import com.scorm.elevate.dtos.chat.ChatRequest;
import com.scorm.elevate.service.aiChatService.AiChatService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
@RequiredArgsConstructor
public class ChatWebSocketController {

	private final AiChatService aiChatService;
	
	@MessageMapping("/chat.send")
	public void handleMessage(
			@Payload @Valid ChatRequest request,
			Principal principal
	) {
		aiChatService.streamReply(principal.getName(), request.message());
	}
}