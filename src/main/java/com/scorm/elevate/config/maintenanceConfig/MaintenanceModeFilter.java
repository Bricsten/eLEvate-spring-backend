package com.scorm.elevate.config.maintenanceConfig;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scorm.elevate.config.platformSettings.SettingKeys;
import com.scorm.elevate.exception.globalExceptionResponseHandler.GlobalExceptionResponseHandler;
import com.scorm.elevate.service.platformSettingService.PlatformSettingService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Set;

/**
 * Applies the maintenance-mode and IP-allowlist settings.
 *
 * <p>Runs after authentication so it can tell an administrator from everyone
 * else: maintenance mode must not lock out the people who need to turn it off.
 */
@Slf4j
@Component
@Order(60)
@RequiredArgsConstructor
public class MaintenanceModeFilter extends OncePerRequestFilter {

	private static final Set<String> ALWAYS_ALLOWED = Set.of(
			"/actuator/health",
			"/error"
	);

	private final PlatformSettingService platformSettingService;
	private final ObjectMapper objectMapper;

	@Override
	protected void doFilterInternal(
			HttpServletRequest request,
			HttpServletResponse response,
			FilterChain filterChain
	) throws ServletException, IOException {

		String path = request.getRequestURI();

		// Health checks keep the container alive and sign-in lets an administrator
		// reach the setting again, so neither may be blocked.
		boolean exempt = ALWAYS_ALLOWED.stream().anyMatch(path::startsWith)
				|| path.contains("/auth/login")
				|| path.contains("/auth/refresh-token")
				|| path.contains("/auth/logout");

		if (exempt || isStaff()) {
			filterChain.doFilter(request, response);
			return;
		}

		if (platformSettingService.getBoolean(SettingKeys.MAINTENANCE_MODE, false)) {
			reject(request, response, HttpStatus.SERVICE_UNAVAILABLE,
					"The platform is undergoing maintenance. Please try again shortly.");
			return;
		}

		if (platformSettingService.getBoolean(SettingKeys.IP_WHITELIST_ENABLED, false)
				&& !isAllowedAddress(request)) {
			log.warn("Blocked {} by IP allowlist for {}", clientAddress(request), path);
			reject(request, response, HttpStatus.FORBIDDEN,
					"Access from your network is not permitted.");
			return;
		}

		filterChain.doFilter(request, response);
	}

	private boolean isStaff() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || !authentication.isAuthenticated()) {
			return false;
		}
		return authentication.getAuthorities().stream()
				.map(GrantedAuthority::getAuthority)
				.anyMatch(authority -> authority.equals("ROLE_ADMIN") || authority.equals("ROLE_SUPER_ADMIN"));
	}

	/** Exact address match, or a prefix ending in "." to allow a simple range. */
	private boolean isAllowedAddress(HttpServletRequest request) {
		List<String> allowed = platformSettingService.getList(SettingKeys.ALLOWED_IPS);
		if (allowed.isEmpty()) {
			// An enabled allowlist with nothing on it would lock everyone out; treat
			// it as not yet configured rather than as "deny all".
			return true;
		}

		String address = clientAddress(request);
		return allowed.stream().anyMatch(entry ->
				entry.equals(address) || (entry.endsWith(".") && address.startsWith(entry))
		);
	}

	private String clientAddress(HttpServletRequest request) {
		String forwarded = request.getHeader("X-Forwarded-For");
		if (forwarded != null && !forwarded.isBlank()) {
			// The proxy appends; the original client is first.
			return forwarded.split(",")[0].trim();
		}
		return request.getRemoteAddr();
	}

	private void reject(
			HttpServletRequest request,
			HttpServletResponse response,
			HttpStatus status,
			String message
	) throws IOException {
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write(objectMapper.writeValueAsString(new GlobalExceptionResponseHandler(
				Instant.now(),
				message,
				status.getReasonPhrase(),
				status.value(),
				status.name(),
				request.getRequestURI(),
				request.getMethod()
		)));
	}
}
