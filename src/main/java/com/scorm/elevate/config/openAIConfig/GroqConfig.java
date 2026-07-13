package com.scorm.elevate.config.openAIConfig;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class GroqConfig {

@Value("${openai.api-key}")
private String apiKey;

@PostConstruct
public void validateConfiguration() {
	if (apiKey == null || apiKey.isBlank()) {
		throw new IllegalStateException("GROQ_API_KEY is not configured. Set it in elevate_scorm_backend/.env.properties before starting the backend.");
	}
}

@Bean
public WebClient groqWebClient() {
	return WebClient.builder()
			       .baseUrl("https://api.groq.com/openai/v1")
			       .defaultHeader("Authorization", "Bearer " + apiKey)
			       .defaultHeader("Content-Type", "application/json")
			       .build();
}
}
