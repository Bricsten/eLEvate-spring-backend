package com.scorm.elevate.controller.notificationController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.notification.NotificationDto;
import com.scorm.elevate.service.notificationService.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * What the platform has to tell the person signed in.
 *
 * <p>Nothing told anybody anything: work was assigned, marked and certified in
 * silence, and the notifyLearners flag the API accepted was read by no service.
 */
@RestController
@RequestMapping("/api/${api.version}/notifications")
@RequiredArgsConstructor
@Tag(name = "Notifications", description = "What happened to you: assignments, marks, certificates")
public class NotificationController {

	private final NotificationService notificationService;

	@Operation(summary = "My notifications, newest first")
	@GetMapping
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<List<NotificationDto>>> list() {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Notifications fetched successfully", 200, notificationService.listMine()
		));
	}

	@Operation(summary = "How many I have not read", description = "Read far more often than the list, so it is its own call.")
	@GetMapping("/unread-count")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<Map<String, Long>>> unreadCount() {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Unread count fetched successfully", 200, Map.of("count", notificationService.unreadCount())
		));
	}

	@Operation(summary = "Mark one as read")
	@PatchMapping("/{notificationId}/read")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<Void>> markRead(@PathVariable UUID notificationId) {
		notificationService.markRead(notificationId);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("Marked as read", 200, null));
	}

	@Operation(summary = "Mark everything as read")
	@PatchMapping("/read-all")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<Map<String, Integer>>> markAllRead() {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"All marked as read", 200, Map.of("updated", notificationService.markAllRead())
		));
	}

	@Operation(
			summary = "What I want emailed to me",
			description = "Everything on until the learner says otherwise."
	)
	@GetMapping("/preferences")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<com.scorm.elevate.dtos.notification.NotificationPreferenceDto>> preferences() {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Preferences fetched successfully", 200, notificationService.myPreferences()
		));
	}

	@Operation(summary = "Change what I want emailed to me")
	@PutMapping("/preferences")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<com.scorm.elevate.dtos.notification.NotificationPreferenceDto>> updatePreferences(
			@RequestBody com.scorm.elevate.dtos.notification.NotificationPreferenceDto request
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"Preferences saved", 200, notificationService.updateMyPreferences(request)
		));
	}
}
