package com.scorm.elevate.controller.authController;
import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.auth.*;
import com.scorm.elevate.dtos.backgroundJob.JobAcceptedDto;
import com.scorm.elevate.service.userService.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/${api.version}/auth")
@RequiredArgsConstructor
@Tag(
		name = "Authentication and Authorization API Endpoints",
		description = "Endpoints for user registration, login, OTP verification, magic link and student management"
)
public class AuthController {
		private final UserService userService;
		private final com.scorm.elevate.service.userService.AdminUserDirectoryService adminUserDirectoryService;

		private static final String REFRESH_TOKEN_COOKIE = "refreshToken";

		@Operation(
				summary = "List the roles that can be assigned",
				description = """
						The roles that actually carry permissions, with a description of each.
						
						The enum holds thirty-one values but only five appear in any authorisation
						rule; an account in one of the others signs in and is then refused
						everywhere. Offering the full list let an administrator pick a role that
						silently did nothing.
						"""
		)
		@GetMapping("/roles")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		public ResponseEntity<CustomSuccessResponseMessage<java.util.List<com.scorm.elevate.dtos.auth.AssignableRoleDto>>> assignableRoles() {
			java.util.List<com.scorm.elevate.dtos.auth.AssignableRoleDto> roles =
					com.scorm.elevate.enums.UserRole.assignable().stream()
							.map(com.scorm.elevate.dtos.auth.AssignableRoleDto::from)
							.toList();

			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Roles fetched successfully", HttpStatus.OK.value(), roles
			));
		}

		@Operation(
				summary = "Create a user in a chosen role",
				description = """
						Creates an account and honours the submitted role.
						
						The admin UI previously posted to /register, which is the public
						self-signup route: it forces STUDENT regardless of the role selected, and
						is gated on the self-registration setting -- so turning that off broke
						admin user creation and told the administrator to ask an administrator
						for an invitation.
						"""
		)
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "User created"),
				@ApiResponse(responseCode = "400", description = "Invalid input, email in use, or a role that grants nothing")
		})
		@PostMapping("/admin/users")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		public ResponseEntity<CustomSuccessResponseMessage<RegistrationResponseDto>> createUserAsAdmin(
				@Valid @RequestBody RegistrationRequestDto request
		) {
			RegistrationResponseDto data = userService.createUserAsAdmin(request);
			return ResponseEntity.status(HttpStatus.CREATED).body(
					new CustomSuccessResponseMessage<>(
							"User created. They will receive an email to set their password.",
							HttpStatus.CREATED.value(),
							data
					)
			);
		}

		@Operation(
				summary = "Register a new user",
				description = "Registers a new user and sends an OTP to their email for verification"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "User registered successfully"),
				@ApiResponse(responseCode = "400", description = "Invalid input or email already in use")
		})
		@PostMapping("/register")
		public ResponseEntity<CustomSuccessResponseMessage < RegistrationResponseDto > > register(
				@Valid @RequestBody RegistrationRequestDto request
		) {
			RegistrationResponseDto data = userService.register(request);
			return ResponseEntity.status(HttpStatus.CREATED).body(
					new CustomSuccessResponseMessage<>(
							"Registration successful. Please check your email for your account verification.",
							HttpStatus.CREATED.value(),
							data
					)
			);
		}
		
		
		@Operation(
				summary = "Create Password",
				description = "Creates a new password using a valid password reset token and logs the user in by issuing JWT cookies"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Password created successfully"),
				@ApiResponse(responseCode = "400", description = "Invalid token or password mismatch"),
				@ApiResponse(responseCode = "401", description = "Token expired or already used")
		})
		@PostMapping("/create-password")
		@ResponseStatus(HttpStatus.CREATED)
		public ResponseEntity<CustomSuccessResponseMessage<Void>> createPassword(
				@RequestParam String token,
				@Valid @RequestBody CreatePasswordRequestDto request,
				HttpServletResponse response
		) {
			userService.createPassword(token, request, response);
			
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							"Password created successfully. You are now logged in.",
							HttpStatus.OK.value(),
							null
					)
			);
		}

		@Operation(
				summary = "Bulk invite users",
				description = "Sends invitation emails to multiple users and creates pending accounts for each email"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "202", description = "Invitations queued; follow the job for progress"),
				@ApiResponse(responseCode = "400", description = "Invalid email list or request body")
		})
		@ResponseStatus(HttpStatus.ACCEPTED)
		@PostMapping("/bulk-invite")
		public ResponseEntity<CustomSuccessResponseMessage<JobAcceptedDto>> bulkInvite(
				@Valid @RequestBody InviteUsersViaEmailAddressDto request
		) {
			// Queued rather than sent inline: sending is paced to the mail provider's
			// rate limit, so any real list outlives the browser's timeout.
			JobAcceptedDto accepted = userService.bulkInvite(request);

			return ResponseEntity.accepted().body(
					new CustomSuccessResponseMessage<>(
							"Invitations queued. You can follow them in the activity tray.",
							HttpStatus.ACCEPTED.value(),
							accepted
					)
			);
		}
		
		@Operation(
				summary = "Login",
				description = "Authenticates a user and sets access and refresh token cookies in the browser"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Login successful"),
				@ApiResponse(responseCode = "400", description = "Invalid credentials or account not verified"),
				@ApiResponse(responseCode = "403", description = "Account blocked or locked")
		})
		@PostMapping("/login")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<LoginResponseDto>> login(
				@Valid @RequestBody LoginRequestDto request,
				HttpServletResponse response
		) {
			LoginResponseDto data = userService.login(request, response);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							"Login successful. Welcome back, " + data.firstName() + "!",
							HttpStatus.OK.value(),
							data
					)
			);
		}

		@Operation(
				summary = "Refresh access token",
				description = "Issues a new access token and refresh token using a valid, unexpired refresh token. " +
						"The previous refresh token is immediately invalidated and cannot be reused."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Token refreshed successfully"),
				@ApiResponse(responseCode = "401", description = "Missing, invalid, expired or revoked refresh token"),
		})
		@PostMapping("/refresh-token")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<RefreshTokenResponseDto>> refreshToken(
				@RequestBody(required = false) RefreshTokenRequestDto request,
				HttpServletRequest httpRequest,
				HttpServletResponse response
		) {
			// Browsers cannot supply the refresh token in the body: it lives in an
			// HttpOnly cookie that JavaScript is not allowed to read. Prefer the
			// cookie and fall back to the body so non-browser API clients still work.
			RefreshTokenResponseDto data = userService.refreshToken(
					resolveRefreshToken(request, httpRequest),
					response
			);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							"Access token refreshed successfully.",
							HttpStatus.OK.value(),
							data
					)
			);
		}

		private RefreshTokenRequestDto resolveRefreshToken(
				RefreshTokenRequestDto body,
				HttpServletRequest request
		) {
			if (body != null && body.refreshToken() != null && !body.refreshToken().isBlank()) {
				return body;
			}

			if (request.getCookies() != null) {
				for (jakarta.servlet.http.Cookie cookie : request.getCookies()) {
					if (REFRESH_TOKEN_COOKIE.equals(cookie.getName())
							&& cookie.getValue() != null
							&& !cookie.getValue().isBlank()) {
						return new RefreshTokenRequestDto(cookie.getValue());
					}
				}
			}

			throw new com.scorm.elevate.exception.unAuthorizedException.UnAuthorizedException(
					"No refresh token supplied. Please log in again."
			);
		}

		@Operation(
				summary = "Logout",
				description = "Logs the user out by clearing token cookies and blacklisting the access token"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Logout successful"),
				@ApiResponse(responseCode = "401", description = "Unauthorized")
		})
		@PostMapping("/logout")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<Void>> logout(
				HttpServletRequest request,
				HttpServletResponse response
		) {
			userService.logout(request, response);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							"You have been logged out successfully.",
							HttpStatus.OK.value(),
							null
					)
			);
		}
		
		
		@Operation(
				summary = "Send magic link",
				description = "Sends a magic link to the user's email for passwordless login"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Magic link sent successfully"),
				@ApiResponse(responseCode = "400", description = "Account not verified or blocked")
		})
		@PostMapping("/magic-link/send")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<Void>> sendMagicLink(
				@Valid @RequestBody MagicLinkRequestDto request
		) {
			userService.sendMagicLink(request);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							"Magic link has been sent to your email address. It expires in 15 minutes.",
							HttpStatus.OK.value(),
							null
					)
			);
		}
		
		
		@Operation(
				summary = "Verify magic link",
				description = "Verifies the magic link token and logs the user in by setting token cookies"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Magic link verified and login successful"),
				@ApiResponse(responseCode = "400", description = "Invalid or expired magic link")
		})
		@PostMapping("/magic-link/verify")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<LoginResponseDto>> verifyMagicLink(
				@RequestParam VerifyMagicLinkToken token,
				HttpServletResponse response
		) {
			LoginResponseDto data = userService.verifyMagicLink(token, response);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							"Magic link verified. Welcome back, " + data.firstName() + "!",
							HttpStatus.OK.value(),
							data
					)
			);
		}
		
		@Operation(
				summary = "Resend magic link",
				description = "Resends a new magic link to the user's email address"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Magic link resent successfully"),
				@ApiResponse(responseCode = "400", description = "Account not verified or blocked")
		})
		@PostMapping("/magic-link/resend")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<Void>> resendMagicLink(
				@Valid @RequestBody MagicLinkRequestDto request
		) {
			userService.resendMagicLink(request);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							"A new magic link has been sent to your email address.",
							HttpStatus.OK.value(),
							null
					)
			);
		}
		
		
		@Operation(
				summary = "Fetch all students",
				description = "Returns a list of all registered students. Accessible by ADMIN only"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Students fetched successfully"),
				@ApiResponse(responseCode = "401", description = "Unauthorized"),
				@ApiResponse(responseCode = "403", description = "Forbidden - Admin access required")
		})
		@ResponseStatus(HttpStatus.OK)
		@GetMapping("/students")
		public ResponseEntity<CustomSuccessResponseMessage<List<StudentResponseDto>>> fetchAllStudents() {
			List<StudentResponseDto> students = userService.fetchAllStudents();
			return ResponseEntity.ok()
					       .cacheControl ( CacheControl.maxAge ( 5, TimeUnit.MINUTES ).cachePublic () )
					       .body ( 	new CustomSuccessResponseMessage<>(
					students.isEmpty()
							? "No students found."
							: students.size() + " student(s) retrieved successfully.",
					HttpStatus.OK.value(),
					students
			) );
		}
		
		@Operation(
				summary = "Fetch student by ID",
				description = "Returns a single student by their ID. Accessible by ADMIN only"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Student fetched successfully"),
				@ApiResponse(responseCode = "401", description = "Unauthorized"),
				@ApiResponse(responseCode = "403", description = "Forbidden - Admin access required"),
				@ApiResponse(responseCode = "404", description = "Student not found")
		})
		@GetMapping("/students/{id}")
		public ResponseEntity<CustomSuccessResponseMessage<StudentResponseDto>> fetchStudentById(
				@PathVariable UUID id
		) {
			StudentResponseDto student = userService.fetchStudentById(id);
			
			return ResponseEntity.ok()
					       .cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES).cachePublic())
					       .body(new CustomSuccessResponseMessage<>(
							       "Student retrieved successfully.",
							       HttpStatus.OK.value(),
							       student
					       ));
		}
		
		@Operation(
				summary = "Delete a student",
				description = "Permanently deletes a student by their ID. Accessible by ADMIN only"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Student deleted successfully"),
				@ApiResponse(responseCode = "400", description = "User is not a student"),
				@ApiResponse(responseCode = "404", description = "Student not found"),
				@ApiResponse(responseCode = "403", description = "Forbidden - Admin access required")
		})
		@DeleteMapping("/students/{studentId}")
		@ResponseStatus(HttpStatus.NO_CONTENT)
		public ResponseEntity<CustomSuccessResponseMessage<Void>> deleteStudent(
				@PathVariable UUID studentId
		) {
			userService.deleteStudent(studentId);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							"Student deleted successfully.",
							HttpStatus.OK.value(),
							null
					)
			);
		}
		
		@Operation(
				summary = "Count total students",
				description = "Returns the total number of registered students. Accessible by ADMIN only"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Student count retrieved successfully"),
				@ApiResponse(responseCode = "401", description = "Unauthorized"),
				@ApiResponse(responseCode = "403", description = "Forbidden - Admin access required")
		})
		@GetMapping("/students/count")
		public ResponseEntity<CustomSuccessResponseMessage<Long>> countTotalStudents() {
			long count = userService.countTotalStudents();
			return ResponseEntity.ok()
					       .cacheControl ( CacheControl.maxAge ( 5, TimeUnit.MINUTES ).cachePublic () )
					       .body ( new CustomSuccessResponseMessage<>(
					"Total number of students retrieved successfully.",
					HttpStatus.OK.value(),
					count
			) );
		}
		
		@Operation(
				summary = "Login with Google",
				description = "Authenticates a user via Firebase Google sign-in and sets token cookies"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Google login successful"),
				@ApiResponse(responseCode = "400", description = "Invalid Firebase token"),
				@ApiResponse(responseCode = "401", description = "Unauthorized")
		})
		@PostMapping("/google-login")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<LoginResponseDto>> googleLogin(
				@Valid @RequestBody GoogleAuthRequestDto request,
				HttpServletResponse response
		) {
			LoginResponseDto data = userService.loginWithGoogle(request.idToken(), response);
			String message = "Login via Google is successful";
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							message,
							HttpStatus.OK.value(),
							data
					)
			);
		}
		
		@Operation(
				summary = "Block a student account",
				description = "Blocks a student account preventing them from logging in"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Student blocked successfully"),
				@ApiResponse(responseCode = "400", description = "Student already blocked or user is not a student"),
				@ApiResponse(responseCode = "404", description = "Student not found"),
				@ApiResponse(responseCode = "403", description = "Forbidden - Admin access required")
		})
		@ResponseStatus(HttpStatus.OK)
		@PatchMapping("/students/{studentId}/block")
		public ResponseEntity<CustomSuccessResponseMessage<Void>> blockStudent(
				@PathVariable UUID studentId
		) {
			userService.blockStudent(studentId);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							"Student account blocked successfully.",
							HttpStatus.OK.value(),
							null
					)
			);
		}
		
		@Operation(
				summary = "List every account",
				description = """
						Users and Access listed students only, so promoting somebody made their
						account vanish from the page: it could not be found, changed back or
						blocked. Optionally narrowed to one role.
						"""
		)
		@GetMapping("/admin/users")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		public ResponseEntity<CustomSuccessResponseMessage<List<AdminUserResponseDto>>> listUsers(
				@RequestParam(required = false) com.scorm.elevate.enums.UserRole role
		) {
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Users fetched successfully", HttpStatus.OK.value(), adminUserDirectoryService.listUsers(role)
			));
		}

		@Operation(
				summary = "List invitations that have not been accepted",
				description = "Who has been invited and never set up their account, expired links included."
		)
		@GetMapping("/admin/invitations")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		public ResponseEntity<CustomSuccessResponseMessage<List<AdminUserResponseDto>>> listInvitations() {
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Invitations fetched successfully", HttpStatus.OK.value(),
					adminUserDirectoryService.listPendingInvitations()
			));
		}

		@Operation(
				summary = "Send an invitation again",
				description = """
						An invitation that went to spam was a dead end: the account already
						existed, so re-inviting the address was refused as registered and no
						second link could be sent.
						"""
		)
		@PostMapping("/admin/invitations/{userId}/resend")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		public ResponseEntity<CustomSuccessResponseMessage<Void>> resendInvitation(@PathVariable UUID userId) {
			adminUserDirectoryService.resendInvitation(userId);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Invitation sent again.", HttpStatus.OK.value(), null
			));
		}

		@Operation(
				summary = "Cancel an invitation",
				description = "Withdraws an invitation that has not been accepted, freeing the address."
		)
		@DeleteMapping("/admin/invitations/{userId}")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		public ResponseEntity<CustomSuccessResponseMessage<Void>> cancelInvitation(@PathVariable UUID userId) {
			adminUserDirectoryService.cancelInvitation(userId);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Invitation cancelled.", HttpStatus.OK.value(), null
			));
		}

		@Operation(
				summary = "Block or unblock any account",
				description = """
						Blocking refused anything that was not a student, so an administrator
						who promoted somebody could no longer suspend them. Refuses to act on
						your own account, or on the last super admin.
						"""
		)
		@PatchMapping("/admin/users/{userId}/blocked")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		public ResponseEntity<CustomSuccessResponseMessage<Void>> setUserBlocked(
				@PathVariable UUID userId,
				@RequestParam boolean blocked
		) {
			adminUserDirectoryService.setBlocked(userId, blocked);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					blocked ? "Account blocked." : "Account unblocked.", HttpStatus.OK.value(), null
			));
		}

		@Operation(
				summary = "Delete any account",
				description = "Deleting refused anything that was not a student. Refuses your own account and the last super admin."
		)
		@DeleteMapping("/admin/users/{userId}")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		public ResponseEntity<CustomSuccessResponseMessage<Void>> deleteUser(@PathVariable UUID userId) {
			adminUserDirectoryService.deleteUser(userId);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Account deleted.", HttpStatus.OK.value(), null
			));
		}

		@Operation(
				summary = "Change a user's role",
				description = """
						Moves an account to a different role.

						There was no way to do this, so an account created as a student stayed
						one: promoting somebody meant deleting them and inviting them again
						under another address. Only roles that actually carry permissions are
						accepted, and the last super admin cannot be demoted.
						"""
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Role changed"),
				@ApiResponse(responseCode = "400", description = "Role grants nothing, or this is the last super admin"),
				@ApiResponse(responseCode = "404", description = "User not found")
		})
		@PatchMapping("/admin/users/{userId}/role")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		public ResponseEntity<CustomSuccessResponseMessage<Void>> changeUserRole(
				@PathVariable UUID userId,
				@Valid @RequestBody ChangeUserRoleRequestDto request
		) {
			userService.changeUserRole(userId, request.role());
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Role updated.", HttpStatus.OK.value(), null
			));
		}

		@Operation(
				summary = "Unblock a student account",
				description = "Unblocks a previously blocked student account restoring their access"
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Student unblocked successfully"),
				@ApiResponse(responseCode = "400", description = "Student is not blocked or user is not a student"),
				@ApiResponse(responseCode = "404", description = "Student not found"),
				@ApiResponse(responseCode = "403", description = "Forbidden - Admin access required")
		})
		@PatchMapping("/students/{studentId}/unblock")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<Void>> unblockStudent(
				@PathVariable UUID studentId
		) {
			userService.unblockStudent(studentId);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							"Student account unblocked successfully.",
							HttpStatus.OK.value(),
							null
					)
			);
		}
		
		@PostMapping("/forgot-password")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<Map<String, Object>> forgotPassword(
				@Valid @RequestBody ForgotPasswordRequestDto request) {
			
			userService.forgotPassword(request);
			
			return ResponseEntity.ok(Map.of(
					"message", "Password reset link sent. Please check your email.",
					"statusCode", 200
			));
		}
		
		@PostMapping("/reset-password")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<Map<String, Object>> resetPassword(
				@RequestParam String token,
				@Valid @RequestBody ResetPasswordRequestDto request
		) {
			String decodedToken = URLDecoder.decode(token, StandardCharsets.UTF_8);
			userService.resetPassword(decodedToken, request);
			return ResponseEntity.ok(Map.of(
					"message", "Password reset successfully. You can now login with your new password.",
					"statusCode", 200
			));
		}
		
}