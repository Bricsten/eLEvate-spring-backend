package com.scorm.elevate.controller.scormDraftController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.scormDraft.CreateScormDraftRequestDto;
import com.scorm.elevate.dtos.scormDraft.ScormAssetUploadResponseDto;
import com.scorm.elevate.dtos.scormDraft.ScormDraftResponseDto;
import com.scorm.elevate.dtos.scormDraft.ScormDraftStructureRequestDto;
import com.scorm.elevate.dtos.scormDraft.UpdateScormDraftRequestDto;
import com.scorm.elevate.service.scormDraftService.ScormDraftService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/${api.version}/scorm-drafts")
@RequiredArgsConstructor
@Tag(name = "SCORM Draft Endpoints", description = "Endpoints for scratch-authoring SCORM packages")
public class ScormDraftController {

	private final ScormDraftService scormDraftService;

	@Operation(summary = "Upload a SCORM draft asset", description = "Uploads an image, video, audio, or document asset to MinIO for use in authored SCORM packages.")
	@ApiResponse(responseCode = "200", description = "Asset uploaded successfully")
	@PostMapping(value = "/assets/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<CustomSuccessResponseMessage<ScormAssetUploadResponseDto>> uploadAsset(
			@RequestPart("file") MultipartFile file
	) {
		ScormAssetUploadResponseDto response = scormDraftService.uploadAsset(file);
		return ResponseEntity.ok(
				new CustomSuccessResponseMessage<>("SCORM asset uploaded successfully", 200, response)
		);
	}

	@Operation(summary = "Create a SCORM draft", description = "Creates a new scratch-authoring draft package.")
	@ApiResponse(responseCode = "201", description = "SCORM draft created successfully")
	@PostMapping
	public ResponseEntity<CustomSuccessResponseMessage<ScormDraftResponseDto>> createDraft(
			@Valid @RequestBody CreateScormDraftRequestDto requestDto
	) {
		ScormDraftResponseDto response = scormDraftService.createDraft(requestDto);
		return ResponseEntity.status(HttpStatus.CREATED).body(
				new CustomSuccessResponseMessage<>("SCORM draft created successfully", 201, response)
		);
	}

	@Operation(summary = "List SCORM drafts", description = "Returns all scratch-authoring drafts.")
	@GetMapping
	public ResponseEntity<CustomSuccessResponseMessage<List<ScormDraftResponseDto>>> listDrafts() {
		List<ScormDraftResponseDto> response = scormDraftService.listDrafts();
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM drafts fetched successfully", 200, response));
	}

	@Operation(summary = "Get a SCORM draft", description = "Returns a single draft by ID.")
	@GetMapping("/{id}")
	public ResponseEntity<CustomSuccessResponseMessage<ScormDraftResponseDto>> getDraft(@PathVariable UUID id) {
		ScormDraftResponseDto response = scormDraftService.getDraft(id);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM draft fetched successfully", 200, response));
	}

	@Operation(summary = "Update a SCORM draft", description = "Updates a draft's metadata.")
	@PutMapping("/{id}")
	public ResponseEntity<CustomSuccessResponseMessage<ScormDraftResponseDto>> updateDraft(
			@PathVariable UUID id,
			@Valid @RequestBody UpdateScormDraftRequestDto requestDto
	) {
		ScormDraftResponseDto response = scormDraftService.updateDraft(id, requestDto);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM draft updated successfully", 200, response));
	}

	@Operation(summary = "Replace draft structure", description = "Replaces the lessons, quizzes, and assets for a draft.")
	@PutMapping("/{id}/structure")
	public ResponseEntity<CustomSuccessResponseMessage<ScormDraftResponseDto>> replaceStructure(
			@PathVariable UUID id,
			@Valid @RequestBody ScormDraftStructureRequestDto requestDto
	) {
		ScormDraftResponseDto response = scormDraftService.replaceStructure(id, requestDto);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM draft structure updated successfully", 200, response));
	}

	@Operation(summary = "Get draft structure", description = "Returns the lessons, quizzes, and assets for a draft.")
	@GetMapping("/{id}/structure")
	public ResponseEntity<CustomSuccessResponseMessage<ScormDraftResponseDto>> getStructure(@PathVariable UUID id) {
		ScormDraftResponseDto response = scormDraftService.getStructure(id);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM draft structure fetched successfully", 200, response));
	}

	@Operation(summary = "Export draft as SCORM ZIP", description = "Exports the authored draft as a SCORM-compatible ZIP package.")
	@GetMapping(value = "/{id}/export", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
	public ResponseEntity<byte[]> exportDraft(@PathVariable UUID id) {
		byte[] zipBytes = scormDraftService.exportDraft(id);
		String filename = "scorm-draft-" + id + ".zip";

		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
				.header(HttpHeaders.CONTENT_TYPE, "application/zip")
				.header(HttpHeaders.CONTENT_LENGTH, String.valueOf(zipBytes.length))
				.body(zipBytes);
	}

	@Operation(summary = "Delete a SCORM draft", description = "Deletes a draft and all of its authored structure.")
	@DeleteMapping("/{id}")
	public ResponseEntity<CustomSuccessResponseMessage<Void>> deleteDraft(@PathVariable UUID id) {
		scormDraftService.deleteDraft(id);
		return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM draft deleted successfully", 200, null));
	}
}
