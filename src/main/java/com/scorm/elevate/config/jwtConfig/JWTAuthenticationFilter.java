package com.scorm.elevate.config.jwtConfig;
import com.scorm.elevate.enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.Optional;
@Slf4j
@Component
@RequiredArgsConstructor
public class JWTAuthenticationFilter extends OncePerRequestFilter {

			private final JWTConfig jwtConfig;
			
			private static final String BEARER_PREFIX       = "Bearer ";
			private static final String ACCESS_TOKEN_COOKIE = "accessToken";
			
			
			@Override
			protected void doFilterInternal(
					HttpServletRequest request,
					HttpServletResponse response,
					FilterChain filterChain
			) throws ServletException, IOException {
				
				// A bad or expired token must not short-circuit the chain. Aborting here
				// also blocked /auth/refresh-token — the one endpoint that can recover
				// an expired session — and every other permitAll route. Instead leave
				// the context unauthenticated and let the authorization layer decide:
				// public endpoints proceed, protected ones get a 401 from the
				// AuthenticationEntryPoint.
				try {
					String token = resolveToken(request);
					
					if (StringUtils.hasText(token) && SecurityContextHolder.getContext().getAuthentication() == null) {
						processAuthentication(token, request);
					}
					
				} catch (ExpiredJwtException e) {
					log.debug("JWT token has expired: {}", e.getMessage());
					SecurityContextHolder.clearContext();
					
				} catch (JwtException e) {
					log.debug("Invalid JWT token: {}", e.getMessage());
					SecurityContextHolder.clearContext();
					
				} catch (Exception e) {
					log.warn("Unexpected error while authenticating request: {}", e.getMessage());
					SecurityContextHolder.clearContext();
				}
				
				filterChain.doFilter(request, response);
			}
			
			
			private String resolveToken(HttpServletRequest request) {
				
				if (request.getCookies() != null) {
					Optional<Cookie> jwtCookie = Arrays.stream(request.getCookies())
							                             .filter(c -> ACCESS_TOKEN_COOKIE.equals(c.getName()))
							                             .findFirst();
					if (jwtCookie.isPresent()) {
						return jwtCookie.get().getValue();
					}
				}
				
				String bearerToken = request.getHeader(HttpHeaders.AUTHORIZATION);
				if (StringUtils.hasText(bearerToken) && bearerToken.startsWith(BEARER_PREFIX)) {
					return bearerToken.substring(BEARER_PREFIX.length());
				}
				
				return null;
			}
			
			private void processAuthentication(String token, HttpServletRequest request) {
				Claims claims  = jwtConfig.validateToken(token);
				String email   = claims.getSubject();
				String roleStr = claims.get("role", String.class);
				
				if (!StringUtils.hasText(email)) {
					log.warn("JWT token has no subject");
					return;
				}
				
				UserRole userRole = parseRole(roleStr);
				String authority  = "ROLE_" + userRole.name();
				
				UsernamePasswordAuthenticationToken authToken =
						new UsernamePasswordAuthenticationToken(
								email,
								null,
								Collections.singletonList(new SimpleGrantedAuthority(authority))
						);
				
				authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
				SecurityContextHolder.getContext().setAuthentication(authToken);
				log.debug("Authenticated user: {} with role: {}", email, userRole);
			}
			
			private UserRole parseRole(String roleStr) {
				if (!StringUtils.hasText(roleStr)) {
					log.warn("No role found in JWT, defaulting to STUDENT");
					return UserRole.STUDENT;
				}
				try {
					return UserRole.valueOf(roleStr);
				} catch (IllegalArgumentException e) {
					log.warn("Unknown role '{}' in JWT, defaulting to STUDENT", roleStr);
					return UserRole.STUDENT;
				}
			}
}
