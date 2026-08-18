package com.scorm.elevate.config.corsConfig;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import java.util.Arrays;
import java.util.List;

@Configuration
public class CorsConfiguration  {

		@Value("${cors.allowed-origins}")
		private String allowedOrigins;

		@Value("${cors.allowed-methods}")
		private String allowedMethods;

		@Bean
		public CorsConfigurationSource corsConfigurationSource() {
			// Default policy: only the trusted dashboard origins, with credentials (cookies).
			org.springframework.web.cors.CorsConfiguration dashboard = new org.springframework.web.cors.CorsConfiguration();

			List<String> origins = Arrays.stream(allowedOrigins.split(","))
					                       .map(String::trim)
					                       .toList();
			dashboard.setAllowedOrigins(origins);

			List<String> methods = Arrays.stream(allowedMethods.split(","))
					                       .map(String::trim)
					                       .toList();
			dashboard.setAllowedMethods(methods);

			dashboard.setAllowedHeaders(List.of(
					"Authorization",
					"Content-Type",
					"Accept",
					"X-Requested-With",
					"Origin",
					"Access-Control-Request-Method",
					"Access-Control-Request-Headers"
			));

			dashboard.setExposedHeaders(List.of(
					"Authorization",
					"Access-Control-Allow-Origin",
					"Access-Control-Allow-Credentials"
			));

			dashboard.setAllowCredentials(true);
			dashboard.setMaxAge(3600L);

			// Public ingest policy: exported SCORM packages run on arbitrary external LMS domains
			// (SCORM Cloud, Moodle, etc.) that we cannot whitelist. This endpoint is authenticated by
			// a per-registration token, not by origin, so any origin may POST here. allowedOriginPatterns
			// with credentials echoes the caller's origin (required because navigator.sendBeacon sends
			// requests in credentials mode), instead of an illegal "*"-with-credentials response.
			org.springframework.web.cors.CorsConfiguration ingest = new org.springframework.web.cors.CorsConfiguration();
			ingest.setAllowedOriginPatterns(List.of("*"));
			ingest.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
			ingest.setAllowedHeaders(List.of(
					"Content-Type",
					"Accept",
					"Origin",
					"X-Registration-Token",
					"Access-Control-Request-Method",
					"Access-Control-Request-Headers"
			));
			ingest.setAllowCredentials(true);
			ingest.setMaxAge(3600L);

			UrlBasedCorsConfigurationSource dashboardSource = new UrlBasedCorsConfigurationSource();
			dashboardSource.registerCorsConfiguration("/**", dashboard);

			// Route by path + method: only the package-ingest POST (and its preflight) gets the open
			// policy; the admin GET on the same path keeps the credentialed dashboard policy.
			return (CorsConfigurationSource) request -> {
				if (isPackageIngest(request)) {
					return ingest;
				}
				return dashboardSource.getCorsConfiguration(request);
			};
		}

		private boolean isPackageIngest(HttpServletRequest request) {
			String path = request.getRequestURI();
			if (path == null) {
				return false;
			}
			// Every endpoint an exported package calls cross-origin from an external LMS
			// (statements, certificate claim, live config, participation, resume state).
			// All are authenticated by a per-registration token, so any origin may reach them.
			return path.endsWith("/xapi/statements")
					|| path.contains("/xapi/certificates/")
					|| path.endsWith("/xapi/packages/config")
					|| path.contains("/xapi/participation/")
					|| path.endsWith("/xapi/activities/state");
		}
}
