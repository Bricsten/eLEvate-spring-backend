package com.scorm.elevate.config.jwtConfig;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtChannelInterceptor implements ChannelInterceptor {

		private final JWTConfig jwtConfig;
		
		@Override
		public Message<?> preSend( Message <?> message, MessageChannel channel) {
			StompHeaderAccessor accessor =
					MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
			
			if (accessor == null || !StompCommand.CONNECT.equals(accessor.getCommand())) {
				return message;
			}
			
			// 1. Try cookie placed by the handshake handler
			Map <String, Object> sessionAttributes = accessor.getSessionAttributes();
			String token = sessionAttributes != null
					               ? (String) sessionAttributes.get("accessToken")
					               : null;
			
			// 2. Fallback: STOMP Authorization header (useful for native WS clients / Postman)
			if (!StringUtils.hasText(token)) {
				String authHeader = accessor.getFirstNativeHeader("Authorization");
				if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
					token = authHeader.substring(7);
				}
			}
			
			if (!StringUtils.hasText(token)) {
				log.warn("WebSocket CONNECT: no token found, rejecting");
				throw new MessageDeliveryException ("Authentication required");
			}
			
			try {
				Claims claims = jwtConfig.validateToken(token);
				String email  = claims.getSubject();
				String role   = claims.get("role", String.class);
				
				UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
						email,
						null,
						Collections.singletonList(new SimpleGrantedAuthority ("ROLE_" + role))
				);
				accessor.setUser(auth);
				
			} catch ( ExpiredJwtException e) {
				throw new MessageDeliveryException("Token expired");
			} catch ( JwtException e) {
				throw new MessageDeliveryException("Invalid token");
			}
			
			return message;
		}
}