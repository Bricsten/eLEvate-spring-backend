package com.scorm.elevate.controller.backgroundJobController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.backgroundJob.BackgroundJobDto;
import com.scorm.elevate.entity.user.User;
import com.scorm.elevate.exception.notFoundException.NotFoundException;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.backgroundJobService.BackgroundJobService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Lets the browser watch work that outlived its request.
 *
 * <p>Polled every couple of seconds while a job is active, so the handlers stay
 * cheap: a single row read, no joins.
 */
@RestController
@RequestMapping("/api/${api.version}/jobs")
@RequiredArgsConstructor
@Tag(name = "Background Jobs", description = "Progress and results for queued work such as SCORM package publishing")
public class BackgroundJobController {

	private final BackgroundJobService backgroundJobService;
	private final UserRepository userRepository;

	@Operation(summary = "Get one job's progress and result")
	@GetMapping("/{jobId}")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<BackgroundJobDto>> get(@PathVariable UUID jobId) {
		BackgroundJobDto job = backgroundJobService.get(jobId, currentUserId(), isStaff());
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("Job fetched successfully", 200, job));
	}

	@Operation(
			summary = "List my active and recent jobs",
			description = "Everything still running plus anything that finished in the last 12 hours, so the "
					+ "progress tray can be restored after a page reload."
	)
	@GetMapping("/mine")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<List<BackgroundJobDto>>> listMine() {
		List<BackgroundJobDto> jobs = backgroundJobService.listMine(currentUserId());
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("Jobs fetched successfully", 200, jobs));
	}

	@Operation(
			summary = "Cancel a job that has not started",
			description = "A job already running is left alone; stopping it midway could leave a partly written package."
	)
	@PostMapping("/{jobId}/cancel")
	@PreAuthorize("isAuthenticated()")
	public ResponseEntity<CustomSuccessResponseMessage<BackgroundJobDto>> cancel(@PathVariable UUID jobId) {
		BackgroundJobDto job = backgroundJobService.cancel(jobId, currentUserId(), isStaff());
		return ResponseEntity.status(HttpStatus.OK)
				.body(new CustomSuccessResponseMessage<>("Job cancelled", 200, job));
	}

	private UUID currentUserId() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null || authentication.getName() == null) {
			throw new NotFoundException("No authenticated user.");
		}
		return userRepository.findByEmail(authentication.getName())
				.map(User::getId)
				.orElseThrow(() -> new NotFoundException("Authenticated user not found: " + authentication.getName()));
	}

	/** Administrators can inspect any job when supporting an author. */
	private boolean isStaff() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication == null) {
			return false;
		}
		return authentication.getAuthorities().stream()
				.map(Object::toString)
				.anyMatch(role -> role.equals("ROLE_ADMIN") || role.equals("ROLE_SUPER_ADMIN"));
	}
}
