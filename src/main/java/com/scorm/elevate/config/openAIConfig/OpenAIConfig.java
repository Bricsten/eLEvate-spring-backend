package com.scorm.elevate.config.openAIConfig;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenAIConfig {
		
		@Value("${openai.api-key}")
		private String apiKey;
		
		@Value("${openai.base-url}")
		private String baseUrl;
		
		@Bean
		public OpenAIClient openAIClient() {
			return OpenAIOkHttpClient.builder()
					       .apiKey(apiKey)
					       .baseUrl (baseUrl)
					       .build();
		}
}