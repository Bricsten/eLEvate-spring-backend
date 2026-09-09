package com.scorm.elevate.config.openAIConfig;
import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@Configuration
public class GroqConfig {

/**
 * How long to wait for a completion before giving up.
 *
 * <p>The chat call is made with {@code block()} on the request thread, so a
 * connection that stalls holds a Tomcat worker for as long as it stays open.
 * Without a timeout that is forever, and enough stalled chats take the whole
 * API down rather than just the assistant.
 */
private static final Duration RESPONSE_TIMEOUT = Duration.ofSeconds(60);
private static final int      CONNECT_TIMEOUT_MILLIS = 10_000;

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
	HttpClient httpClient = HttpClient.create()
			                        .responseTimeout(RESPONSE_TIMEOUT)
			                        .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MILLIS)
			                        .doOnConnected(connection -> connection.addHandlerLast(
					                        new ReadTimeoutHandler(RESPONSE_TIMEOUT.toSeconds(), TimeUnit.SECONDS)
			                        ));

	return WebClient.builder()
			       .clientConnector(new ReactorClientHttpConnector(httpClient))
			       .baseUrl("https://api.groq.com/openai/v1")
			       .defaultHeader("Authorization", "Bearer " + apiKey)
			       .defaultHeader("Content-Type", "application/json")
			       .build();
}
}
