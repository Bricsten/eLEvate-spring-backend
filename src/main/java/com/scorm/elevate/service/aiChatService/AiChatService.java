package com.scorm.elevate.service.aiChatService;

import com.scorm.elevate.dtos.chat.ChatResponse;
import com.scorm.elevate.dtos.chat.ChatTokenResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AiChatService {

		private final WebClient             groqWebClient;
		private final SimpMessagingTemplate messagingTemplate;
		
		@Value("${groq.model}")
		private String model;
		
		@Value("${groq.max-tokens}")
		private int maxTokens;
		
		private static final String SYSTEM_PROMPT = """
		            You are a helpful AI learning assistant for an e-learning platform.
		            You help students understand course content, clarify concepts,
		            and guide them through their learning journey.
		            Be clear, concise, and encouraging in all responses.
		            """;
		
		public ChatResponse chat(String userMessage) {
			log.info("Chatbot REST request received");
			
			Map<String, Object> requestBody = Map.of(
					"model",      model,
					"max_tokens", maxTokens,
					"messages",   List.of(
							Map.of("role", "system", "content", SYSTEM_PROMPT),
							Map.of("role", "user",   "content", userMessage)
					)
			);
			
			Map<?, ?> response = groqWebClient.post()
					                     .uri("/chat/completions")
					                     .bodyValue(requestBody)
					                     .retrieve()
					                     .bodyToMono(Map.class)
					                     .block();
			
			String reply = extractReply(response);
			
			return new ChatResponse(UUID.randomUUID().toString(), reply, Instant.now());
		}
		
		public void streamReply(String userEmail, String userMessage) {
			log.info("WebSocket stream request for user: {}", userEmail);
			
			Map<String, Object> requestBody = Map.of(
					"model",      model,
					"max_tokens", maxTokens,
					"stream",     true,
					"messages",   List.of(
							Map.of("role", "system", "content", SYSTEM_PROMPT),
							Map.of("role", "user",   "content", userMessage)
					)
			);
			
			groqWebClient.post()
					.uri("/chat/completions")
					.bodyValue(requestBody)
					.retrieve()
					.bodyToFlux(String.class)
					.filter(line -> line.startsWith("data:") && !line.contains("[DONE]"))
					.map(line -> line.substring(5).trim())
					.subscribe(
							(String token) -> {
								messagingTemplate.convertAndSendToUser(
										userEmail,
										"/queue/chat.response",
										new ChatTokenResponse(token, false)
								);
							},
							(Throwable error) -> {
								log.error("Stream error for {}: {}", userEmail, error.getMessage());
								messagingTemplate.convertAndSendToUser(
										userEmail,
										"/queue/chat.response",
										new ChatTokenResponse("[Error occurred]", true)
								);
							},
							() -> messagingTemplate.convertAndSendToUser(
									userEmail,
									"/queue/chat.response",
									new ChatTokenResponse("", true)  // signals end of stream
							)
					);
		}
		
		@SuppressWarnings("unchecked")
		private String extractReply(Map<?, ?> response) {
			List<Map<?, ?>> choices = (List<Map<?, ?>>) response.get("choices");
			Map<?, ?> message = (Map<?, ?>) choices.get(0).get("message");
			return (String) message.get("content");
		}
		
		private String extractStreamToken(String jsonChunk) {
			try {
				int contentIndex = jsonChunk.indexOf("\"content\":\"");
				if (contentIndex == -1) return null;
				
				int start = contentIndex + 11; // length of "content":"
				int end   = jsonChunk.indexOf("\"", start);
				if (end == -1) return null;
				
				String token = jsonChunk.substring(start, end);
				
				return token
						       .replace("\\n", "\n")
						       .replace("\\t", "\t")
						       .replace("\\\"", "\"")
						       .replace("\\\\", "\\");
				
			} catch (Exception e) {
				log.warn("Could not parse stream chunk: {}", jsonChunk);
				return null;
			}
		}
}