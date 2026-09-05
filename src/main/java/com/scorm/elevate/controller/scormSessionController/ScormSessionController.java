package com.scorm.elevate.controller.scormSessionController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.scormSession.ScormContentSessionSummaryDto;
import com.scorm.elevate.dtos.scormSession.CreateScormSessionRequestDto;
import com.scorm.elevate.dtos.scormSession.ScormSessionResponseDto;
import com.scorm.elevate.dtos.scormSession.UpdateScormSessionProgressRequestDto;
import com.scorm.elevate.service.scormSessionService.ScormSessionService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/${api.version}/scorm-sessions")
@RequiredArgsConstructor
public class ScormSessionController {

	private final ScormSessionService scormSessionService;

	@PostMapping
	public ResponseEntity<CustomSuccessResponseMessage<ScormSessionResponseDto>> createOrResumeSession(
			@Valid @RequestBody CreateScormSessionRequestDto requestDto
	) {
		ScormSessionResponseDto response = scormSessionService.createOrResumeSession(requestDto);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM session created successfully", 200, response));
	}

	@GetMapping("/{id}")
	public ResponseEntity<CustomSuccessResponseMessage<ScormSessionResponseDto>> getSession(@PathVariable UUID id) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM session fetched successfully", 200, scormSessionService.getSession(id)));
	}

	@PatchMapping("/{id}/progress")
	public ResponseEntity<CustomSuccessResponseMessage<ScormSessionResponseDto>> updateProgress(
			@PathVariable UUID id,
			@RequestBody UpdateScormSessionProgressRequestDto requestDto
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM session progress updated successfully", 200, scormSessionService.updateProgress(id, requestDto)));
	}

	@PostMapping("/{id}/finish")
	public ResponseEntity<CustomSuccessResponseMessage<ScormSessionResponseDto>> finishSession(@PathVariable UUID id) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM session finished successfully", 200, scormSessionService.finishSession(id)));
	}

	@Operation(summary = "Session summaries for several packages in one request")
	@PostMapping("/content/summaries")
	public ResponseEntity<CustomSuccessResponseMessage<List<ScormContentSessionSummaryDto>>> getPackageSummaries(
			@RequestBody List<UUID> scormContentIds,
			@RequestParam(defaultValue = "5") int limit
	) {
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
				"SCORM package session summaries fetched successfully",
				200,
				scormSessionService.getPackageSessionSummaries(scormContentIds, limit)));
	}

	@GetMapping("/content/{scormContentId}/summary")
	public ResponseEntity<CustomSuccessResponseMessage<ScormContentSessionSummaryDto>> getPackageSummary(
			@PathVariable UUID scormContentId,
			@RequestParam(defaultValue = "5") int limit
	) {
		ScormContentSessionSummaryDto response = scormSessionService.getPackageSessionSummary(scormContentId, limit);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM package session summary fetched successfully", 200, response));
	}
}
