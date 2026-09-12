package com.scorm.elevate.config.securityConfig;
import com.scorm.elevate.config.corsConfig.CorsConfiguration;
import com.scorm.elevate.config.firebaseAuthenticationConfig.FirebaseAuthenticationFilter;
import com.scorm.elevate.config.jwtConfig.JWTAuthenticationFilter;
import com.scorm.elevate.exception.globalExceptionResponseHandler.GlobalExceptionResponseHandler;
import lombok.RequiredArgsConstructor;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
@Slf4j
@Configuration
@EnableWebSecurity
// Ten controllers annotate their endpoints with @PreAuthorize, but Spring Boot
// does not enable method security by default, so every one of those annotations
// was being ignored. Endpoints relying on them fell through to the catch-all
// .anyRequest().authenticated(), which let any signed-in user reach them --
// including admin-only assignment data.
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

		private final CorsConfiguration corsConfig;
		private final ObjectMapper objectMapper;
		private final JWTAuthenticationFilter jwtAuthenticationFilter;
		private final FirebaseAuthenticationFilter firebaseAuthenticationFilter;
		private final com.scorm.elevate.config.maintenanceConfig.MaintenanceModeFilter maintenanceModeFilter;
		@Value ( "${api.version}" )
		private String apiVersion;

		@Value("${cors.allowed-origins:${FRONTEND_DOMAINS:http://localhost:3000}}")
		private String allowedOrigins;
		
		private String[] publicEndpoints ( ) {
			String base = "/api/" + apiVersion + "/auth";
			return new String[] {
					base + "/register" ,
					base + "/login" ,
					base + "/logout" ,
					base + "/refresh-token" ,
					base + "/google-login" ,
					base + "/magic-link/send" ,
					base + "/magic-link/verify" ,
					base + "/magic-link/resend" ,
					base + "/forgot-password" ,
					base + "/reset-password" ,
					base + "/create-password",
					"/v3/api-docs/**" ,
					"/swagger-ui/**" ,
					"/swagger-ui.html",
					"/ws/chat/**",
					"/ws/chat/info/**",
					"/error",
					"/actuator/health",
					"/actuator/health/**"
			};
		}

		private String buildFrameAncestorsDirective() {
			if (allowedOrigins == null || allowedOrigins.isBlank()) {
				return "http://localhost:3000";
			}
			return java.util.Arrays.stream(allowedOrigins.split(","))
					.map(String::trim)
					.filter(origin -> !origin.isBlank())
					.reduce((left, right) -> left + " " + right)
					.orElse("http://localhost:3000");
		}
		
		@Bean
		public BCryptPasswordEncoder passwordEncoder ( ) {
			return new BCryptPasswordEncoder ( );
		}
		
		@Bean
		public AuthenticationManager authenticationManager (
				AuthenticationConfiguration authenticationConfiguration
		) throws Exception {
			return authenticationConfiguration.getAuthenticationManager ( );
		}
		
		@Bean
		public AccessDeniedHandler accessDeniedHandler ( ) {
			return ( request , response , accessDeniedException ) -> {
				log.warn ( "Access denied for [{}] {}: {}" ,
						request.getMethod ( ) ,
						request.getRequestURI ( ) ,
						accessDeniedException.getMessage ( )
				);
				
				response.setStatus ( HttpStatus.FORBIDDEN.value ( ) );
				response.setContentType ( MediaType.APPLICATION_JSON_VALUE );
				response.setCharacterEncoding ( StandardCharsets.UTF_8.name ( ) );
				
				GlobalExceptionResponseHandler error = new GlobalExceptionResponseHandler (
						Instant.now ( ) ,
						"Access denied" ,
						"You do not have permission to access this resource" ,
						HttpStatus.FORBIDDEN.value ( ) ,
						"FORBIDDEN" ,
						request.getRequestURI ( ) ,
						request.getMethod ( )
				);
				
				response.getWriter ( ).write ( objectMapper.writeValueAsString ( error ) );
			};
		}
		
		@Bean
		public AuthenticationEntryPoint authenticationEntryPoint ( ) {
			return ( request , response , authException ) -> {
				log.warn ( "Unauthorized access for [{}] {}: {}" ,
						request.getMethod ( ) ,
						request.getRequestURI ( ) ,
						authException.getMessage ( )
				);
				
				response.setStatus ( HttpStatus.UNAUTHORIZED.value ( ) );
				response.setContentType ( MediaType.APPLICATION_JSON_VALUE );
				response.setCharacterEncoding ( StandardCharsets.UTF_8.name ( ) );
				
				GlobalExceptionResponseHandler error = new GlobalExceptionResponseHandler (
						Instant.now ( ) ,
						"Unauthorized" ,
						"Authentication is required to access this resource" ,
						HttpStatus.UNAUTHORIZED.value ( ) ,
						"UNAUTHORIZED" ,
						request.getRequestURI ( ) ,
						request.getMethod ( )
				);
				
				response.getWriter ( ).write ( objectMapper.writeValueAsString ( error ) );
			};
		}
		
		@Bean
		public SecurityFilterChain securityFilterChain ( HttpSecurity http ) throws Exception {
			String frameAncestors = buildFrameAncestorsDirective();
			http
					.cors ( cors -> cors
							                .configurationSource ( corsConfig.corsConfigurationSource ( ) )
					)
					.csrf ( AbstractHttpConfigurer::disable )
					.headers(headers -> headers
							.frameOptions(frame -> frame.disable())
							.contentSecurityPolicy(csp -> csp.policyDirectives(
									"frame-ancestors 'self' " + frameAncestors
							))
					)
					.sessionManagement ( session -> session
							                                .sessionCreationPolicy ( SessionCreationPolicy.STATELESS )
					)
					.authorizeHttpRequests ( auth -> auth
							                                 .requestMatchers ( publicEndpoints ( ) ).permitAll ()
									                         .requestMatchers ( "/actuator/**" ).hasAnyRole ( "ADMIN", "SUPER_ADMIN" )
							                                 // ─── Authentication and Authorization Management endpoints ─────────────────────────────────────────────────────
							                                 
							                                 .requestMatchers ( HttpMethod.GET , "/api/" + apiVersion + "/auth/students" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" )
							                                 .requestMatchers ( HttpMethod.GET , "/api/" + apiVersion + "/auth/students/count" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" )
							                                 .requestMatchers ( HttpMethod.GET , "/api/" + apiVersion + "/auth/students/*" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" )
							                                 .requestMatchers ( HttpMethod.DELETE , "/api/" + apiVersion + "/auth/students/**" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" )
							                                 .requestMatchers ( HttpMethod.PATCH , "/api/" + apiVersion + "/auth/students/*/block" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" , "PRINCIPAL" )
							                                 .requestMatchers ( HttpMethod.PATCH , "/api/" + apiVersion + "/auth/students/*/unblock" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" , "PRINCIPAL" )
							                                 .requestMatchers ( HttpMethod.POST , "/api/" + apiVersion + "/auth/bulk-invite" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" )
							                                 // Creating an account in a chosen role, as distinct from /register,
							                                 // which is public self-signup and always produces a learner.
							                                 .requestMatchers ( HttpMethod.POST , "/api/" + apiVersion + "/auth/admin/users" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" )
							                                 .requestMatchers ( HttpMethod.PATCH , "/api/" + apiVersion + "/auth/admin/users/**" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" )
							                                 .requestMatchers ( HttpMethod.GET , "/api/" + apiVersion + "/auth/admin/users" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" )
							                                 .requestMatchers ( HttpMethod.DELETE , "/api/" + apiVersion + "/auth/admin/users/**" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" )
							                                 .requestMatchers ( "/api/" + apiVersion + "/auth/admin/invitations/**" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" )
							                                 .requestMatchers ( HttpMethod.GET , "/api/" + apiVersion + "/auth/roles" ).hasAnyRole ( "ADMIN" , "SUPER_ADMIN" )
							                                 
							                                 
							                                 // ─── Course Management endpoints ──────────────────────────────────────────
							                                 
							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/courses/add-course").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/courses/bulk").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/courses/*/duplicate").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/courses").permitAll()
							                                 // Ordered before the public course reads below: completion is
							                                 // per-learner and must not be readable anonymously.
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/courses/*/completion").authenticated()
							                                 // Per-learner progress. Must precede the public course reads below,
							                                 // or it would be readable anonymously like the course catalogue.
							                                 .requestMatchers("/api/" + apiVersion + "/courses/*/progress/**").authenticated()
							                                 // A learner's own notes, bookmarks and video positions. Like
							                                 // progress, this must precede the public course reads below.
							                                 .requestMatchers("/api/" + apiVersion + "/courses/*/lesson-state/**").authenticated()
							                                 .requestMatchers("/api/" + apiVersion + "/notifications/**").authenticated()
							                                 // The course pack bundles a course's material, so it is for people
							                                 // on the course rather than the anonymous catalogue.
							                                 .requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/courses/*/pack").authenticated()
							                                 // Answers for the signed-in learner, so it must not fall through to
							                                 // the public course reads below.
							                                 .requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/courses/*/download-permission").authenticated()
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/courses/**").permitAll()
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/courses/search").permitAll()
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/courses/count").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers(HttpMethod.PATCH,  "/api/" + apiVersion + "/courses/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.DELETE, "/api/" + apiVersion + "/courses/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 
							                                 // ─── SCORM Content Management Endpoints ──────────────────────────────────────────
															 
							                                 .requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/scorm-content/add-scorm-package")
							                                 .hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/scorm-content/bulk")
							                                 .hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/scorm-content/bulk-import")
							                                 .hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 // Queued equivalents of the two upload endpoints. A path that only
							                                 // differs by suffix does not inherit the rule above it, so without
							                                 // these they would fall through to anyRequest().authenticated().
							                                 .requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/scorm-content/add-scorm-package/async")
							                                 .hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/scorm-content/import/async")
							                                 .hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 // Import and validate had no rule of their own, so any signed-in
							                                 // learner could upload a SCORM package into the library.
							                                 .requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/scorm-content/import")
							                                 .hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/scorm-content/validate")
							                                 .hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 // Enrolment. These routes had no rule at all and fell through to
							                                 // anyRequest().authenticated(), leaving them protected only by their
							                                 // @PreAuthorize annotations -- the exact single-layer arrangement that
							                                 // failed silently before method security was switched on. The specific
							                                 // POSTs come first, since the first matching rule wins.
							                                 .requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/course-assignments/self/*").hasRole("STUDENT")
							                                 .requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/course-assignments/me").authenticated()
							                                 .requestMatchers(HttpMethod.PATCH, "/api/" + apiVersion + "/course-assignments/*/progress").authenticated()
							                                 .requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/course-assignments").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers("/api/" + apiVersion + "/course-assignments/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 // Progress for queued work. Ownership is enforced in the service:
							                                 // a job result names the package its owner created.
							                                 .requestMatchers("/api/" + apiVersion + "/jobs/**").authenticated()
							                                 .requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/xapi/statements").permitAll()
							                                 .requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/xapi/statements").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 // xAPI State API — authenticated by per-registration ingest token in the service layer.
							                                 .requestMatchers("/api/" + apiVersion + "/xapi/activities/state").permitAll()
							                                 // External-learner certificate flow — token / signed-claim auth in the service layer.
							                                 .requestMatchers("/api/" + apiVersion + "/xapi/certificates/**").permitAll()
							                                 // Live package config — read by exported packages (registration-token auth in the service).
							                                 .requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/xapi/packages/config").permitAll()
							                                 // Participation activity — registration-token auth in the service layer.
							                                 .requestMatchers("/api/" + apiVersion + "/xapi/participation/**").permitAll()
							                                 .requestMatchers("/api/" + apiVersion + "/xapi/lrs/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers("/api/" + apiVersion + "/scorm-drafts/**")
							                                 .hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/scorm-content/registrations").hasRole("ADMIN")
							                                 .requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/scorm-content/count")
							                                 .hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")

							                                 .requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/scorm-content")
							                                 .permitAll()

							                                 .requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/scorm-content/*")
							                                 .permitAll()

							                                 .requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/scorm-content/search")
							                                 .permitAll()

							                                 .requestMatchers(HttpMethod.PUT, "/api/" + apiVersion + "/scorm-content/*")
							                                 .hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")

							                                 .requestMatchers(HttpMethod.DELETE, "/api/" + apiVersion + "/scorm-content/*")
							                                 .hasAnyRole("ADMIN", "SUPER_ADMIN")
															.requestMatchers(HttpMethod.PATCH, "/api/" + apiVersion + "/scorm-content/*/status").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
															.requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/scorm-content/*/versions/*/restore").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
															.requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/scorm-content/*/download").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER", "STUDENT")
															.requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/scorm-content/*/preview").permitAll()
															.requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/scorm-content/*/document").permitAll()
															.requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/scorm-content/*/launch").permitAll()
															.requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/scorm-content/*/assets/**").permitAll()


							                                 // ─── Profile Management Endpoints ────────────────────────────────────────────
							                                 
							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/profile/student").hasAnyRole("ADMIN", "SUPER_ADMIN", "STUDENT")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/profile/student").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER", "PRINCIPAL", "STUDENT")
							                                 .requestMatchers(HttpMethod.PUT,    "/api/" + apiVersion + "/profile/student/*").hasAnyRole("ADMIN", "SUPER_ADMIN", "STUDENT")
							                                 .requestMatchers(HttpMethod.DELETE, "/api/" + apiVersion + "/profile/student/*").hasAnyRole("ADMIN", "SUPER_ADMIN", "STUDENT")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/profile/student/count").hasAnyRole("ADMIN", "SUPER_ADMIN", "PRINCIPAL")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/profile/student/search").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER", "PRINCIPAL")

							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/profile/staff").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/profile/staff").hasAnyRole("ADMIN", "SUPER_ADMIN", "PRINCIPAL", "TEACHER")
							                                 .requestMatchers(HttpMethod.PUT,    "/api/" + apiVersion + "/profile/staff/*").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.DELETE, "/api/" + apiVersion + "/profile/staff/*").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/profile/staff/count").hasAnyRole("ADMIN", "SUPER_ADMIN", "PRINCIPAL", "TEACHER")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/profile/staff/search").hasAnyRole("ADMIN", "SUPER_ADMIN", "PRINCIPAL", "TEACHER")
							                                 
							                                 // ─── Review Management Endpoints ─────────────────────────────────────────────
							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/review").hasAnyRole("ADMIN", "SUPER_ADMIN", "STUDENT")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/review").permitAll()
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/review/count").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/review/search").permitAll()
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/review/*").permitAll()
							                                 .requestMatchers(HttpMethod.PUT,    "/api/" + apiVersion + "/review/*").hasAnyRole("ADMIN", "SUPER_ADMIN", "STUDENT")
							                                 .requestMatchers(HttpMethod.DELETE, "/api/" + apiVersion + "/review/*").hasAnyRole("ADMIN", "SUPER_ADMIN")
															 
                                                             // ─── Shopping Cart Endpoints ──────────────────────────────────────────────────
							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/cart/items").hasRole("STUDENT")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/cart").hasRole("STUDENT")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/cart/items/*").hasRole("STUDENT")
							                                 .requestMatchers(HttpMethod.DELETE, "/api/" + apiVersion + "/cart/items/*").hasRole("STUDENT")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/cart/count").hasRole("STUDENT")

                                                               // ─── Payment Endpoints ────────────────────────────────────────────────────────
							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/payment/checkout").hasRole("STUDENT")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/payment/history").hasRole("STUDENT")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/payment/history/*").hasRole("STUDENT")
							                                 .requestMatchers(HttpMethod.DELETE, "/api/" + apiVersion + "/payment/history/*").hasRole("STUDENT")
							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/payment/*/refund").hasAnyRole("STUDENT", "ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/payment/*/cancel").hasAnyRole("STUDENT", "ADMIN", "SUPER_ADMIN")
							                                 
							                                 // ─── Feedback Management Endpoints ─────────────────────────────────────────────
							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/feedback")
							                                 .hasAnyRole("ADMIN", "STUDENT")

															 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/feedback")
							                                 .hasAnyRole("ADMIN", "STUDENT")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/learner/certificates").hasAnyRole("STUDENT", "ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 // A learner's own notes, what they are part-way through, and their
							                                 // learning record. Each answers for the signed-in user and takes no
							                                 // id, so there is nothing to address but yourself.
							                                 // Staff-only console: these answer across every learner and course,
							                                 // which is exactly what a learner must not be able to do.
							                                 .requestMatchers("/api/" + apiVersion + "/admin/console/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/learner/notes").authenticated()
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/learner/continue").authenticated()
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/learner/activity").authenticated()
							                                 
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/feedback")
							                                 .hasAnyRole("ADMIN", "STUDENT")
							                                 
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/feedback/count")
							                                 .hasAnyRole("ADMIN")
							                                 
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/feedback/*")
							                                 .hasAnyRole("ADMIN", "STUDENT")
							                                 
							                                 .requestMatchers(HttpMethod.PUT,    "/api/" + apiVersion + "/feedback/*")
							                                 .hasAnyRole("ADMIN", "STUDENT")
							                                 
							                                 .requestMatchers(HttpMethod.DELETE, "/api/" + apiVersion + "/feedback/*")
							                                 .hasAnyRole("ADMIN")

															 // ─── Certificate Management Endpoints ─────────────────────────────────────────────
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/certificates/templates").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/certificates/templates/*").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers(HttpMethod.PUT,    "/api/" + apiVersion + "/certificates/templates/*").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/certificates").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/certificates/*").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/certificates").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers(HttpMethod.PATCH,  "/api/" + apiVersion + "/certificates/*").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers(HttpMethod.DELETE, "/api/" + apiVersion + "/certificates/*").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers(HttpMethod.POST,   "/api/" + apiVersion + "/certificates/backfill-completions").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/learner/certificates").hasAnyRole("STUDENT", "ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/feedback")
							                                 .hasAnyRole("ADMIN", "STUDENT")
							                                 
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/feedback/count")
							                                 .hasAnyRole("ADMIN")
							                                 
							                                 .requestMatchers(HttpMethod.GET,    "/api/" + apiVersion + "/feedback/*")
							                                 .hasAnyRole("ADMIN", "STUDENT")
							                                 
							                                 .requestMatchers(HttpMethod.PUT,    "/api/" + apiVersion + "/feedback/*")
							                                 .hasAnyRole("ADMIN", "STUDENT")
							                                 
							                                 .requestMatchers(HttpMethod.DELETE, "/api/" + apiVersion + "/feedback/*")
							                                 .hasAnyRole("ADMIN")
							                                 
							                                 // ─── Assignment Endpoints ─────────────────────────────────────────────────
							                                 .requestMatchers(HttpMethod.GET,  "/api/" + apiVersion + "/assignments/mine").hasAnyRole("STUDENT", "ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers(HttpMethod.PATCH, "/api/" + apiVersion + "/assignments/submissions/*/submit").hasAnyRole("STUDENT", "ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers("/api/" + apiVersion + "/assignments/**").hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")

							                                 // ─── SCORM Sessions ───────────────────────────────────────────────────────
							                                 // Learners create and update their own sessions while taking a package.
							                                 .requestMatchers(HttpMethod.POST,  "/api/" + apiVersion + "/scorm-sessions").authenticated()
							                                 .requestMatchers(HttpMethod.PATCH, "/api/" + apiVersion + "/scorm-sessions/*/progress").authenticated()
							                                 .requestMatchers(HttpMethod.POST,  "/api/" + apiVersion + "/scorm-sessions/*/finish").authenticated()
							                                 // Summaries carry every learner's id and completion status for a
							                                 // package, so they are staff-only. Without a rule these fell through
							                                 // to anyRequest().authenticated() and any learner could read them.
							                                 .requestMatchers("/api/" + apiVersion + "/scorm-sessions/content/**")
							                                 .hasAnyRole("ADMIN", "SUPER_ADMIN", "TEACHER")

							                                 // ─── Quiz Attempts ────────────────────────────────────────────────────────
							                                 // Staff reach these too, so a quiz can be exercised from Student View.
							                                 .requestMatchers("/api/" + apiVersion + "/quiz-attempts/**")
							                                 .hasAnyRole("STUDENT", "ADMIN", "SUPER_ADMIN", "TEACHER")

							                                 // ─── Platform Settings ────────────────────────────────────────────────────
							                                 // Readable by any signed-in user so the UI can reflect branding and
							                                 // policy; only administrators may change them.
							                                 .requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/settings/public").permitAll()
							                                 .requestMatchers(HttpMethod.GET, "/api/" + apiVersion + "/settings").authenticated()
							                                 .requestMatchers(HttpMethod.PUT, "/api/" + apiVersion + "/settings").hasAnyRole("ADMIN", "SUPER_ADMIN")

							                                 // ─── AI Chat Endpoints ────────────────────────────────────────────────────
							                                 // Staff need these too: previewing a course as a learner keeps the
							                                 // reviewer's own role, so restricting to STUDENT made the learner
							                                 // assistant unusable from Student View.
							                                 .requestMatchers(HttpMethod.POST, "/api/" + apiVersion + "/chat").hasAnyRole("STUDENT", "ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 .requestMatchers("/api/" + apiVersion + "/ai/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
							                                 .requestMatchers("/api/" + apiVersion + "/ai/learner/**").hasAnyRole("STUDENT", "ADMIN", "SUPER_ADMIN", "TEACHER")
							                                 
							                                 .requestMatchers("/ws/chat/**").permitAll()
															 
							                                 // ─── All endpoints beneath must be authenticated  ─────────────────────────────────────────────────────
							                                 .anyRequest ().authenticated ()
					)
					.exceptionHandling ( exception -> exception
							                                  .accessDeniedHandler ( accessDeniedHandler ( ) )
							                                  .authenticationEntryPoint ( authenticationEntryPoint ( ) )
					)
					.addFilterBefore ( firebaseAuthenticationFilter , UsernamePasswordAuthenticationFilter.class )
					.addFilterBefore ( jwtAuthenticationFilter , FirebaseAuthenticationFilter.class )
					// After authentication, so maintenance mode can recognise an
					// administrator and not lock out the people who can lift it.
					.addFilterAfter ( maintenanceModeFilter , FirebaseAuthenticationFilter.class );
			
			return http.build ();
		}
}
