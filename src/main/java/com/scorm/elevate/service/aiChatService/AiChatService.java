package com.scorm.elevate.service.aiChatService;
import com.scorm.elevate.dtos.chat.ChatResponse;
import com.scorm.elevate.dtos.chat.ChatTokenResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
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
			String reply = generateReply(
					SYSTEM_PROMPT,
					List.of(
							Map.of("role", "user", "content", userMessage)
					)
			);
			
			return new ChatResponse(UUID.randomUUID().toString(), reply, Instant.now());
		}

		public String generateReply(String systemPrompt, List<Map<String, String>> messages) {
			Map<String, Object> requestBody = new LinkedHashMap<>();
			requestBody.put("model", model);
			requestBody.put("max_tokens", maxTokens);
			requestBody.put("messages", buildGroqMessages(systemPrompt, messages));

			try {
				Map<?, ?> response = groqWebClient.post()
						                     .uri("/chat/completions")
						                     .bodyValue(requestBody)
						                     .retrieve()
						                     .bodyToMono(Map.class)
						                     .block();

				return extractReply(response);
			} catch (WebClientResponseException.Unauthorized error) {
				log.error("Groq rejected the API key (model={}): {}", model, error.getResponseBodyAsString());
				throw new IllegalStateException("Groq rejected the API key. Check GROQ_API_KEY on the server.", error);
			} catch (WebClientResponseException.NotFound error) {
				// Groq retires models. When it does, every chat fails with this and
				// nothing else on the platform is affected -- so name the model in the
				// log, because the fix is a GROQ_MODEL change and nothing more.
				log.error("Groq does not recognise model '{}': {}", model, error.getResponseBodyAsString());
				throw new IllegalStateException("Groq does not recognise the configured model '" + model + "'. Set GROQ_MODEL to one the key can use.", error);
			} catch (WebClientResponseException error) {
				log.error("Groq request failed (model={}, status={}): {}", model, error.getStatusCode(), error.getResponseBodyAsString());
				throw new IllegalStateException("Groq request failed: " + error.getStatusCode(), error);
			}
		}
		
		public void streamReply(String userEmail, String userMessage) {
			log.info("WebSocket stream request for user: {}", userEmail);

			Map<String, Object> requestBody = new LinkedHashMap<>();
			requestBody.put("model", model);
			requestBody.put("max_tokens", maxTokens);
			requestBody.put("stream", true);
			requestBody.put("messages", buildGroqMessages(
					SYSTEM_PROMPT,
					List.of(Map.of("role", "user", "content", userMessage))
			));
			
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
										new ChatTokenResponse("Groq rejected the API key. Check GROQ_API_KEY.", true)
								);
							},
							() -> messagingTemplate.convertAndSendToUser(
									userEmail,
									"/queue/chat.response",
									new ChatTokenResponse("", true)  // signals end of stream
							)
					);
		}
		
		/**
		 * Pulls the reply text out of a Groq completion.
		 *
		 * <p>Package-private so it can be tested against real response shapes. It
		 * throws rather than returning null on anything unexpected: a null content
		 * used to be stored verbatim as the assistant's answer, leaving a blank
		 * message in the thread with no error anywhere to explain it.
		 */
		static String extractReply(Map<?, ?> response) {
			if (response == null) {
				throw new IllegalStateException("Groq returned an empty response body");
			}

			if (!(response.get("choices") instanceof List<?> choices) || choices.isEmpty()) {
				throw new IllegalStateException("Groq returned no completion choices: " + response);
			}

			if (!(choices.get(0) instanceof Map<?, ?> choice)
					    || !(choice.get("message") instanceof Map<?, ?> message)) {
				throw new IllegalStateException("Groq returned a choice in an unexpected shape: " + choices.get(0));
			}

			if (!(message.get("content") instanceof String content) || content.isBlank()) {
				throw new IllegalStateException("Groq returned a reply with no content");
			}

			return content;
		}

		private List<Map<String, String>> buildGroqMessages(String systemPrompt, List<Map<String, String>> messages) {
			List<Map<String, String>> groqMessages = new ArrayList<>();
			groqMessages.add(Map.of("role", "system", "content", systemPrompt));
			groqMessages.addAll(messages);
			return groqMessages;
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
