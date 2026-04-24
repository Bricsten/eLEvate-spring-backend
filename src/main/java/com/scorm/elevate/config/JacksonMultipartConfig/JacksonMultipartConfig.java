package com.scorm.elevate.config.JacksonMultipartConfig;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;

import java.util.List;

@Configuration
public class JacksonMultipartConfig {

	@Bean
	public MappingJackson2HttpMessageConverter mappingJackson2HttpMessageConverter(
			ObjectMapper objectMapper
	) {
		MappingJackson2HttpMessageConverter converter =
				new MappingJackson2HttpMessageConverter(objectMapper);
		converter.setSupportedMediaTypes(
				List.of(
						MediaType.APPLICATION_JSON,
						MediaType.APPLICATION_OCTET_STREAM,
						MediaType.MULTIPART_FORM_DATA
				)
		);
		return converter;
	}
}