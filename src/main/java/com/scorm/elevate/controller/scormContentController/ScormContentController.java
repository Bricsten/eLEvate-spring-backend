package com.scorm.elevate.controller.scormContentController;
import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.scormContent.*;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.DifficultyType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.enums.ScormStatus;
import com.scorm.elevate.service.scormContentService.ScormContentService;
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

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/${api.version}/scorm-content")
@RequiredArgsConstructor
@Tag(name = "SCORM Package Management Endpoints", description = "Endpoints for creating, managing, searching and deleting SCORM content packages")
public class ScormContentController {

		private final ScormContentService scormContentService;
		
		@Operation(
				summary = "Create a new SCORM package",
				description = "Uploads a SCORM package (PDF, Excel, Word, Video, Audio) along with a thumbnail image. Files are stored on Cloudinary."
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
				summary = "Update a SCORM package",
				description = "Partially updates a SCORM package. Only provided fields are updated. New files replace old ones on Cloudinary."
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
				summary = "Delete a SCORM package",
				description = "Deletes a SCORM package by ID and removes its associated files from Cloudinary."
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
				@RequestParam(required = false) CategoryType category,
				
				@Parameter(description = "Filter by difficulty level")
				@RequestParam(required = false) DifficultyType difficulty,
				
				@Parameter(description = "Filter by language")
				@RequestParam(required = false) LanguageType language,
				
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
					keyword, category, difficulty, language, status, sortBy, sortDirection, page, size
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
			byte[] zipBytes = scormContentService.downloadScormPackage(id);
			String filename = "scorm-package-" + id + ".zip";
			
			return ResponseEntity.ok()
					       .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
					       .header(HttpHeaders.CONTENT_TYPE, "application/zip")
					       .header(HttpHeaders.CONTENT_LENGTH, String.valueOf(zipBytes.length))
					       .header("X-Content-Type-Options", "nosniff")
					       .body(zipBytes);
		}
}