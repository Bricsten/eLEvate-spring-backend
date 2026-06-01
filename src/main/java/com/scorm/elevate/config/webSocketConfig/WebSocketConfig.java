package com.scorm.elevate.config.webSocketConfig;

import com.scorm.elevate.config.jwtConfig.JwtChannelInterceptor;
import jakarta.servlet.http.Cookie;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;
import java.security.Principal;
import java.util.Map;

@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

		private final JwtChannelInterceptor jwtChannelInterceptor;
		
		@Override
		public void configureMessageBroker( MessageBrokerRegistry registry) {
			registry.enableSimpleBroker("/topic", "/queue");
			registry.setApplicationDestinationPrefixes("/app");
			registry.setUserDestinationPrefix("/user");
		}
		
		@Override
		public void registerStompEndpoints( StompEndpointRegistry registry) {
			registry.addEndpoint("/ws/chat")
					.setAllowedOriginPatterns("*")
					.setHandshakeHandler(cookieHandshakeHandler())
					.withSockJS();
		}
		
		@Override
		public void configureClientInboundChannel( ChannelRegistration registration) {
			registration.interceptors(jwtChannelInterceptor);
		}
		
		@Bean
		public DefaultHandshakeHandler cookieHandshakeHandler() {
			return new DefaultHandshakeHandler() {
				@Override
				protected Principal determineUser(
						ServerHttpRequest request,
						WebSocketHandler wsHandler,
						Map <String, Object> attributes
				) {
					// Cookie is automatically sent by browser on WS upgrade
					if (request instanceof ServletServerHttpRequest servletRequest) {
						Cookie[] cookies = servletRequest.getServletRequest().getCookies();
						if (cookies != null) {
							for (Cookie cookie : cookies) {
								if ("accessToken".equals(cookie.getName())) {
									attributes.put("accessToken", cookie.getValue());
								}
							}
						}
					}
					return super.determineUser(request, wsHandler, attributes);
				}
			};
		}
}