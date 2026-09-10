package com.scorm.elevate.controller.scormContentController;
import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.scormContent.*;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.DifficultyType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.enums.ScormStatus;
import com.scorm.elevate.service.scormContentService.ScormContentService;
import com.scorm.elevate.service.scormAssignmentService.ScormAssignmentService;
import com.scorm.elevate.dtos.backgroundJob.JobAcceptedDto;
import com.scorm.elevate.repository.userRepository.UserRepository;
import com.scorm.elevate.service.backgroundJobService.ScormJobSubmissionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/${api.version}/scorm-content")
@RequiredArgsConstructor
@Tag(name = "SCORM Package Management Endpoints", description = "Endpoints for creating, managing, searching and deleting SCORM content packages")
public class ScormContentController {

		private final ScormContentService scormContentService;
		private final ScormAssignmentService scormAssignmentService;
		private final ScormJobSubmissionService scormJobSubmissionService;
		private final UserRepository userRepository;
		
		@Operation(
				summary = "Create a new SCORM package",
				description = "Uploads a SCORM package ZIP or a supported legacy package file along with a thumbnail image. Files are stored on MinIO."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "SCORM package created successfully"),
				@ApiResponse(responseCode = "400", description = "Invalid input or unsupported file type", content = @Content),
				@ApiResponse(responseCode = "500", description = "Internal server error", content = @Content)
		})
		@PostMapping(value = "add-scorm-package", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<CreateScormContentResponseDto>> createScormPackage(
				@Valid @ModelAttribute CreateScormContentRequestDto requestDto
		) {
			CreateScormContentResponseDto response = scormContentService.createScormPackage(requestDto);
			return ResponseEntity.status(HttpStatus.CREATED).body(
					new CustomSuccessResponseMessage<>("SCORM package created successfully", 201, response)
			);
		}

		@Operation(
				summary = "Import a SCORM package ZIP",
				description = "Imports a SCORM ZIP from another LMS or authoring tool, parses imsmanifest.xml, and normalizes the package metadata before saving it."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "SCORM package imported successfully"),
				@ApiResponse(responseCode = "400", description = "Invalid SCORM ZIP or manifest", content = @Content)
		})
		@PostMapping(value = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<CreateScormContentResponseDto>> importScormPackage(
				@ModelAttribute ImportScormContentRequestDto requestDto
		) {
			CreateScormContentResponseDto response = scormContentService.importScormPackage(requestDto);
			return ResponseEntity.status(HttpStatus.CREATED).body(
					new CustomSuccessResponseMessage<>("SCORM package imported successfully", 201, response)
			);
		}

		@Operation(
				summary = "Queue a SCORM package for creation",
				description = """
						Accepts the upload and returns immediately with a job id to poll.
						
						The synchronous endpoint held the browser's connection open while the
						package was uploaded to storage, parsed and indexed; anything slower than
						the proxy's read timeout surfaced to the author as a hung spinner with no
						way to tell whether the package had been created. Here the request lasts
						only as long as the bytes take to arrive, and the rest is a queued job
						whose real progress the author can watch -- or walk away from.
						"""
		)
		@ApiResponses({
				@ApiResponse(responseCode = "202", description = "Upload accepted and queued for processing"),
				@ApiResponse(responseCode = "400", description = "Invalid input or unsupported file type", content = @Content)
		})
		@PostMapping(value = "/add-scorm-package/async", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<JobAcceptedDto>> createScormPackageAsync(
				@Valid @ModelAttribute CreateScormContentRequestDto requestDto,
				@Parameter(description = "Status to apply once the package exists; defaults to PUBLISHED")
				@RequestParam(value = "targetStatus", required = false) ScormStatus targetStatus
		) {
			JobAcceptedDto accepted = scormJobSubmissionService.submitCreate(
					requestDto, currentUserId(), targetStatus != null ? targetStatus : ScormStatus.PUBLISHED
			);
			return ResponseEntity.status(HttpStatus.ACCEPTED).body(
					new CustomSuccessResponseMessage<>("Package queued for publishing", 202, accepted)
			);
		}

		@Operation(
				summary = "Queue a SCORM ZIP for import",
				description = "The import equivalent of the queued create endpoint; returns a job id to poll."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "202", description = "Upload accepted and queued for processing"),
				@ApiResponse(responseCode = "400", description = "Invalid SCORM ZIP or manifest", content = @Content)
		})
		@PostMapping(value = "/import/async", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<JobAcceptedDto>> importScormPackageAsync(
				@ModelAttribute ImportScormContentRequestDto requestDto
		) {
			JobAcceptedDto accepted = scormJobSubmissionService.submitImport(requestDto, currentUserId());
			return ResponseEntity.status(HttpStatus.ACCEPTED).body(
					new CustomSuccessResponseMessage<>("Package queued for import", 202, accepted)
			);
		}

		private UUID currentUserId() {
			var authentication = org.springframework.security.core.context.SecurityContextHolder
					.getContext().getAuthentication();
			if (authentication == null || authentication.getName() == null) {
				throw new com.scorm.elevate.exception.notFoundException.NotFoundException("No authenticated user.");
			}
			return userRepository.findByEmail(authentication.getName())
					.map(com.scorm.elevate.entity.user.User::getId)
					.orElseThrow(() -> new com.scorm.elevate.exception.notFoundException.NotFoundException(
							"Authenticated user not found: " + authentication.getName()));
		}

		@Operation(
				summary = "Validate a SCORM ZIP package",
				description = """
		                Validates a SCORM ZIP before upload. The ZIP must include imsmanifest.xml
		                and a resolvable launch resource. Use this endpoint to validate imports from
		                external LMSs or authoring tools before saving the package.
		                """
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "SCORM ZIP validation completed"),
				@ApiResponse(responseCode = "400", description = "Invalid ZIP or missing manifest", content = @Content)
		})
		@PostMapping(value = "/validate", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<ScormZipValidationResponseDto>> validateScormZip(
				@RequestPart("uploadPackages") MultipartFile uploadPackages
		) {
			ScormZipValidationResponseDto response = scormContentService.validateScormPackage(uploadPackages);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM ZIP validation completed", 200, response));
		}
		
		@Operation(
				summary = "Get all SCORM packages",
				description = "Returns a flat list of all SCORM packages without pagination. Use the search endpoint for filtered/paginated results."
		)
		@ApiResponse(responseCode = "200", description = "SCORM packages fetched successfully")
		@GetMapping
		public ResponseEntity<CustomSuccessResponseMessage<List<CreateScormContentResponseDto>>> getAllScormPackages() {
			List<CreateScormContentResponseDto> response = scormContentService.getAllScormPackages();
			return ResponseEntity.ok()
					       .cacheControl ( CacheControl.maxAge ( 5, TimeUnit.MINUTES ).cachePublic () )
					       .body ( 	new CustomSuccessResponseMessage<>("SCORM packages fetched successfully", 200, response) );
		}
		
		@Operation(
				summary = "Get a SCORM package by ID",
				description = "Returns a single SCORM package by its UUID."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "SCORM package fetched successfully"),
				@ApiResponse(responseCode = "404", description = "SCORM package not found", content = @Content)
		})
		@GetMapping("/{id}")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<CreateScormContentResponseDto>> getScormPackageById(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id
		) {
			CreateScormContentResponseDto response = scormContentService.getScormPackageById(id);
			return ResponseEntity.ok()
					       .cacheControl ( CacheControl.maxAge ( 5, TimeUnit.MINUTES ).cachePublic () )
					       .body ( new CustomSuccessResponseMessage<>("SCORM package fetched successfully", 200, response) );
		}

		@Operation(
				summary = "Get SCORM manifest details",
				description = "Returns the parsed imsmanifest.xml metadata and resource list for a SCORM package."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "SCORM manifest fetched successfully"),
				@ApiResponse(responseCode = "404", description = "SCORM manifest not found", content = @Content)
		})
		@GetMapping("/{id}/manifest")
		public ResponseEntity<CustomSuccessResponseMessage<ScormManifestResponseDto>> getScormManifest(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id
		) {
			ScormManifestResponseDto response = scormContentService.getScormManifest(id);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM manifest fetched successfully", 200, response));
		}

		@Operation(
				summary = "Get SCORM package version history",
				description = "Returns the persisted version snapshots for a SCORM package."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "SCORM package versions fetched successfully"),
				@ApiResponse(responseCode = "404", description = "SCORM package not found", content = @Content)
		})
		@GetMapping("/{id}/versions")
		public ResponseEntity<CustomSuccessResponseMessage<List<ScormPackageVersionResponseDto>>> getScormPackageVersions(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id
		) {
			List<ScormPackageVersionResponseDto> response = scormContentService.getScormPackageVersions(id);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM package versions fetched successfully", 200, response));
		}

		@Operation(
				summary = "Restore a SCORM package version",
				description = "Re-publishes an earlier version as a new current version (non-destructive). Returns the refreshed version history."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "SCORM package version restored successfully"),
				@ApiResponse(responseCode = "400", description = "Version already current or package unavailable", content = @Content),
				@ApiResponse(responseCode = "404", description = "SCORM package or version not found", content = @Content)
		})
		@PostMapping("/{id}/versions/{versionNumber}/restore")
		public ResponseEntity<CustomSuccessResponseMessage<List<ScormPackageVersionResponseDto>>> restoreScormPackageVersion(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id,
				@Parameter(description = "Version number to restore", required = true)
				@PathVariable int versionNumber
		) {
			List<ScormPackageVersionResponseDto> response = scormContentService.restoreVersion(id, versionNumber);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM package version restored successfully", 200, response));
		}

		@Operation(
				summary = "Get SCORM package files",
				description = "Returns the stored package file snapshots for a SCORM package."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "SCORM package files fetched successfully"),
				@ApiResponse(responseCode = "404", description = "SCORM package not found", content = @Content)
		})
		@GetMapping("/{id}/files")
		public ResponseEntity<CustomSuccessResponseMessage<List<ScormPackageFileResponseDto>>> getScormPackageFiles(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id
		) {
			List<ScormPackageFileResponseDto> response = scormContentService.getScormPackageFiles(id);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM package files fetched successfully", 200, response));
		}

		@Operation(
				summary = "Get SCORM launch context",
				description = "Creates or resumes a learner session and returns the package details, manifest, and launch URL in one response."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "SCORM launch context fetched successfully"),
				@ApiResponse(responseCode = "404", description = "SCORM package not found", content = @Content)
		})
		@PostMapping(value = "/{id}/launch-context", consumes = MediaType.APPLICATION_JSON_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<ScormLaunchContextResponseDto>> getLaunchContext(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id,
				@Valid @RequestBody ScormLaunchContextRequestDto requestDto
		) {
			ScormLaunchContextResponseDto response = scormContentService.getLaunchContext(id, requestDto);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>("SCORM launch context fetched successfully", 200, response));
		}
		
		@Operation(
				summary = "Update a SCORM package",
				description = "Partially updates a SCORM package. Only provided fields are updated. New files replace old ones in MinIO."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "SCORM package updated successfully"),
				@ApiResponse(responseCode = "404", description = "SCORM package not found", content = @Content),
				@ApiResponse(responseCode = "400", description = "Invalid input", content = @Content)
		})
		@PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<CreateScormContentResponseDto>> updateScormPackage(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id,
				@ModelAttribute UpdateScormContentRequestDto requestDto
		) {
			CreateScormContentResponseDto response = scormContentService.updateScormPackage(id, requestDto);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("SCORM package updated successfully", 200, response)
			);
		}
		

		@Operation(
				summary = "Change a SCORM package's publication status",
				description = "Publishes, unpublishes, archives or returns a package to draft."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Status updated successfully"),
				@ApiResponse(responseCode = "400", description = "Invalid target status, or package has no content to publish", content = @Content),
				@ApiResponse(responseCode = "404", description = "SCORM package not found", content = @Content)
		})
		@PatchMapping(value = "/{id}/status", consumes = MediaType.APPLICATION_JSON_VALUE)
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<CreateScormContentResponseDto>> changeScormPackageStatus(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id,
				@Valid @RequestBody ScormStatusUpdateRequestDto requestDto
		) {
			CreateScormContentResponseDto response = scormContentService.changeStatus(id, requestDto.status());
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							"SCORM package status updated to " + requestDto.status() + ".",
							200,
							response
					)
			);
		}


		@Operation(
				summary = "Copy a SCORM package",
				description = """
						Creates an unpublished, private copy so an author can make a variant
						without re-uploading the ZIP. The copy references the same stored
						content, so nothing large is transferred.
						"""
		)
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "Copy created"),
				@ApiResponse(responseCode = "404", description = "SCORM package not found", content = @Content)
		})
		@PostMapping("/{id}/duplicate")
		@ResponseStatus(HttpStatus.CREATED)
		public ResponseEntity<CustomSuccessResponseMessage<CreateScormContentResponseDto>> duplicateScormPackage(
				@Parameter(description = "UUID of the SCORM package to copy", required = true)
				@PathVariable UUID id
		) {
			CreateScormContentResponseDto response = scormContentService.duplicatePackage(id);
			return ResponseEntity.status(HttpStatus.CREATED).body(
					new CustomSuccessResponseMessage<>(
							"Copy created as an unpublished draft.",
							HttpStatus.CREATED.value(),
							response
					)
			);
		}


		@Operation(
				summary = "Delete a SCORM package",
				description = "Deletes a SCORM package by ID and removes its associated files from MinIO."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "SCORM package deleted successfully"),
				@ApiResponse(responseCode = "404", description = "SCORM package not found", content = @Content)
		})
		@DeleteMapping("/{id}")
		@ResponseStatus(HttpStatus.NO_CONTENT)
		public ResponseEntity<CustomSuccessResponseMessage<Void>> deleteScormPackage(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id
		) {
			scormContentService.deleteScormPackage(id);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("SCORM package deleted successfully", 204, null)
			);
		}
		
		
		@Operation(
				summary = "Search SCORM packages",
				description = "Search by keyword across title, description, tags, keywords and author. Filter by category, difficulty, language and status. Supports sorting and pagination."
		)
		@ApiResponse(responseCode = "200", description = "Search results returned successfully")
		@GetMapping("/search")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<PagedResponseDto<CreateScormContentResponseDto>>> searchScormPackages(
				
				@Parameter(description = "Keyword to search in title, description, tags, keywords, author")
				@RequestParam(required = false) String keyword,
				
				@Parameter(description = "Filter by category")
				@RequestParam(required = false) String category,
				
				@Parameter(description = "Filter by difficulty level")
				@RequestParam(required = false) DifficultyType difficulty,
				
				@Parameter(description = "Filter by language")
				@RequestParam(required = false) LanguageType language,

				@Parameter(description = "Filter by visibility")
				@RequestParam(required = false) ContentVisibilityType visibility,
				
				@Parameter(description = "Filter by SCORM status")
				@RequestParam(required = false) ScormStatus status,
				
				@Parameter(description = "Field to sort by (default: createdAt)")
				@RequestParam(required = false, defaultValue = "createdAt") String sortBy,
				
				@Parameter(description = "Sort direction: ASC or DESC (default: DESC)")
				@RequestParam(required = false, defaultValue = "DESC") String sortDirection,
				
				@Parameter(description = "Page number, 0-indexed (default: 0)")
				@RequestParam(required = false, defaultValue = "0") int page,
				
				@Parameter(description = "Page size (default: 10)")
				@RequestParam(required = false, defaultValue = "10") int size
		
		) {
			ScormContentFilterDto filterDto = new ScormContentFilterDto(
					keyword, category, difficulty, language, visibility, status, sortBy, sortDirection, page, size
			);
			
			PagedResponseDto<CreateScormContentResponseDto> response =
					scormContentService.searchScormPackages(filterDto);
			
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Search results fetched successfully", 200, response)
			);
		}
		
		@Operation(
				summary = "Bulk upload SCORM packages",
				description = "Upload multiple SCORM packages in a single request. Maximum 20 packages per request. " +
						              "Each package supports PDF, Excel, Word, Video, and Audio files. " +
						              "If any single item fails, the entire batch is rejected."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "All SCORM packages created successfully"),
				@ApiResponse(responseCode = "400", description = "Invalid input, unsupported file type, or batch limit exceeded", content = @Content),
				@ApiResponse(responseCode = "500", description = "Internal server error", content = @Content)
		})
		@PostMapping(value = "/bulk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<List<CreateScormContentResponseDto>>> bulkCreateScormPackages(
				@ModelAttribute BulkScormContentRequestDto requestDto
		) {
			List<CreateScormContentResponseDto> response =
					scormContentService.bulkCreateScormPackages(requestDto);
			return ResponseEntity.status(HttpStatus.CREATED).body(
					new CustomSuccessResponseMessage<>(
							response.size() + " SCORM package(s) uploaded successfully",
							201,
							response
					)
			);
		}

		@Operation(
				summary = "Bulk import SCORM ZIP packages",
				description = "Import multiple already-created SCORM ZIP files in a single request. Each file is validated and imported independently."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "Bulk import processed successfully"),
				@ApiResponse(responseCode = "400", description = "Invalid input or batch limit exceeded", content = @Content)
		})
		@PostMapping(value = "/bulk-import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<BulkScormImportResponseDto>> bulkImportScormPackages(
				@Valid @ModelAttribute BulkScormImportRequestDto requestDto
		) {
			BulkScormImportResponseDto response = scormContentService.bulkImportScormPackages(requestDto);
			return ResponseEntity.status(HttpStatus.CREATED).body(
					new CustomSuccessResponseMessage<>(
							response.successful() + " of " + response.total() + " SCORM package(s) imported successfully",
							201,
							response
					)
			);
		}
		
		@Operation(
				summary = "Count SCORM packages",
				description = "Returns the total number of SCORM packages broken down by status: DRAFT, PUBLISHED, and ARCHIVED."
		)
		@ApiResponse(responseCode = "200", description = "SCORM package count fetched successfully")
		@GetMapping("/count")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<ScormContentCountDto>> countScormPackages() {
			ScormContentCountDto response = scormContentService.countScormPackages();
			return ResponseEntity.ok()
					       .cacheControl ( CacheControl.maxAge ( 5, TimeUnit.MINUTES ).cachePublic () )
					       .body ( new CustomSuccessResponseMessage<>("SCORM package count fetched successfully", 200, response) );
		}

		@Operation(
				summary     = "Download SCORM package",
				description = """
		                Downloads a fully SCORM 1.2 compliant ZIP package ready to be uploaded
		                to any LMS such as Moodle, TalentLMS, Cornerstone, or Docebo.
		
		                IMPORTANT — This endpoint returns binary ZIP data, not JSON.
		                In Postman: click 'Save Response → Save to a file' and save as .zip
		                Do NOT view the response as JSON — it will appear as garbled binary text.
		                """
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "SCORM ZIP file — save as .zip"),
				@ApiResponse(responseCode = "404", description = "SCORM package not found")
		})
		@GetMapping("/{id}/download")
		public ResponseEntity<byte[]> downloadScormPackage(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id
		) {
			// Learners may only download packages assigned to them with download access; staff download anything.
			scormAssignmentService.assertCurrentUserCanDownload(id);
			byte[] zipBytes = scormContentService.downloadScormPackage(id);
			String filename = "scorm-package-" + id + ".zip";
			
			return ResponseEntity.ok()
					       .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
					       .header(HttpHeaders.CONTENT_TYPE, "application/zip")
					       .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(zipBytes.length))
					       .header("X-Content-Type-Options", "nosniff")
					       .body(zipBytes);
		}

		@Operation(
				summary = "Preview SCORM package in browser",
				description = """
				Returns a responsive, self-contained HTML page (no external dependencies)
				that presents the package professionally in any browser — desktop, mobile,
				or an embedded WebView — without requiring a download or an LMS.
				"""
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Rendered HTML preview"),
				@ApiResponse(responseCode = "404", description = "SCORM package not found")
		})
		@GetMapping(value = "/{id}/preview", produces = MediaType.TEXT_HTML_VALUE)
		public ResponseEntity<String> previewScormPackage(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id
		) {
			String html = scormContentService.previewScormPackage(id);
			return ResponseEntity.ok()
					.contentType(MediaType.TEXT_HTML)
					.body(html);
		}

		@Operation(
				summary = "Launch SCORM package",
				description = """
		                Returns a backend-generated HTML launch page for the SCORM package.
		                ZIP-based packages show import/export metadata; legacy playable files are embedded directly.
		                """
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "SCORM launch page returned successfully"),
				@ApiResponse(responseCode = "404", description = "SCORM package not found", content = @Content)
		})
		@GetMapping(value = "/{id}/launch", produces = MediaType.TEXT_HTML_VALUE)
		public ResponseEntity<String> launchScormPackage(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id
		) {
			String html = scormContentService.launchScormPackage(id);
			return ResponseEntity.ok()
					.header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
					.header("X-Content-Type-Options", "nosniff")
					.body(html);
		}

		@Operation(
				summary = "Get a file from inside a SCORM ZIP package",
				description = "Serves an individual asset from a SCORM ZIP using its internal path so the package can render with the original folder structure."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "SCORM asset returned successfully"),
				@ApiResponse(responseCode = "404", description = "SCORM asset not found", content = @Content)
		})
		@GetMapping("/{id}/assets/{*assetPath}")
		public ResponseEntity<byte[]> getScormPackageAsset(
				@Parameter(description = "UUID of the SCORM package", required = true)
				@PathVariable UUID id,
				@Parameter(description = "Path to the internal asset inside the ZIP", required = true)
				@PathVariable String assetPath
		) {
			ScormPackageAssetResponseDto response = scormContentService.getScormPackageAsset(id, assetPath);
			return ResponseEntity.ok()
					.header(HttpHeaders.CONTENT_TYPE, response.contentType())
					.header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + response.fileName() + "\"")
					.header("X-Content-Type-Options", "nosniff")
					.body(response.content());
		}

	@Operation(
			summary = "Upload a SCORM package ZIP",
			description = """
                Uploads a raw SCORM ZIP package (HTML/CSS/JS/quizzes + imsmanifest.xml).
                All metadata — title, description, SCORM version, launch file, and resource
                list — is auto-derived from the manifest. Only .zip files are accepted;
                anything else is rejected with 400.
                """
	)
	@ApiResponses({
			@ApiResponse(responseCode = "201", description = "SCORM package uploaded successfully"),
			@ApiResponse(responseCode = "400", description = "Missing file, non-ZIP file, or invalid SCORM package", content = @Content)
	})
	@PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public ResponseEntity<CustomSuccessResponseMessage<CreateScormContentResponseDto>> uploadScormPackage(
			@Parameter(description = "SCORM package ZIP file", required = true)
			@RequestPart("packageFile") MultipartFile packageFile
	) {
		CreateScormContentResponseDto response = scormContentService.uploadScormPackage(packageFile);
		return ResponseEntity.status(HttpStatus.CREATED).body(
				new CustomSuccessResponseMessage<>("SCORM package uploaded successfully", 201, response)
		);
	}

	@Operation(
			summary = "Serve a SCORM package's underlying document",
			description = "Streams the raw document bytes (PDF/image/video/etc.) server-side, "
					+ "so the client never talks to storage directly."
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Document bytes returned"),
			@ApiResponse(responseCode = "404", description = "SCORM package not found")
	})
	@GetMapping("/{id}/document")
	public ResponseEntity<byte[]> serveDocument(@PathVariable UUID id) {
		byte[] bytes = scormContentService.serveDocumentBytes(id);
		String contentType = scormContentService.resolveDocumentContentType(id);

		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_TYPE, contentType)
				.header("X-Content-Type-Options", "nosniff")
				.body(bytes);
	}

	@Operation(
			summary = "Fetch SCORM package download registrations",
			description = """
            Returns all SCORM package download/registration records, each with its
            registrationId. Use a registrationId from this list to test xAPI statement
            ingestion (POST /xapi/statements) without needing to re-download a package.
            Optionally filter by scormContentId.
            """
	)
	@ApiResponses({
			@ApiResponse(responseCode = "200", description = "Registrations returned successfully")
	})
	@GetMapping("/registrations")
	public ResponseEntity<CustomSuccessResponseMessage<List<ScormRegistrationResponseDto>>> fetchScormRegistrations(
			@Parameter(description = "Optional SCORM content UUID to filter registrations by package")
			@RequestParam(required = false) UUID scormContentId
	) {
		List<ScormRegistrationResponseDto> registrations = scormContentService.fetchScormRegistrations(scormContentId);
		return ResponseEntity.ok(
				new CustomSuccessResponseMessage<>("SCORM registrations retrieved successfully", 200, registrations)
		);
	}
}
