package com.scorm.elevate.controller.profileController;

import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.profile.*;
import com.scorm.elevate.enums.GenderType;
import com.scorm.elevate.service.profileService.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/${api.version}/profile")
@Tag(name = "Profile Management Endpoints", description = "Endpoints for managing student and staff member profiles")
@RequiredArgsConstructor
public class ProfileController {

		private final ProfileService profileService;
		
		// ─── Student Endpoints ───────────────────────────────────────────────────────
		
		@Operation(summary = "Create a student profile", description = "Creates a new student profile with an optional profile image uploaded to Cloudinary")
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "Student profile created successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "400", description = "Validation error or duplicate email", content = @Content),
				@ApiResponse(responseCode = "500", description = "Internal server error",               content = @Content)
		})
		@PostMapping(value = "/student", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		@ResponseStatus(HttpStatus.CREATED)
		public ResponseEntity<CustomSuccessResponseMessage<CreateStudentProfileResponseDto>> createStudentProfile(
				@Valid @RequestPart("data") CreateStudentProfileRequestDto dto,
				@RequestPart(value = "image", required = false)
				@Parameter(description = "Optional profile image (JPEG, PNG, WEBP, GIF — max 5MB)")
				MultipartFile image
		) {
			CreateStudentProfileResponseDto data = profileService.createStudentProfile(dto, image);
			return ResponseEntity.status(HttpStatus.CREATED).body(new CustomSuccessResponseMessage<>(
					"Student profile created successfully",
					HttpStatus.CREATED.value(),
					data
			));
		}
		
		@Operation(summary = "Fetch all student profiles", description = "Returns a paginated list of all student profiles")
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Student profiles fetched successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "500", description = "Internal server error", content = @Content)
		})
		@GetMapping("/student")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<Page<CreateStudentProfileResponseDto>>> fetchStudentProfiles(
				@PageableDefault(size = 10, sort = "fullName") Pageable pageable
		) {
			Page<CreateStudentProfileResponseDto> data = profileService.fetchStudentProfiles(pageable);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Student profiles fetched successfully",
					HttpStatus.OK.value(),
					data
			));
		}
		
		@Operation(summary = "Update a student profile", description = "Updates an existing student profile by ID with an optional new profile image")
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Student profile updated successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "404", description = "Profile not found",  content = @Content),
				@ApiResponse(responseCode = "400", description = "Validation error",   content = @Content)
		})
		@PutMapping(value = "/student/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<CreateStudentProfileResponseDto>> updateStudentProfile(
				@PathVariable UUID id,
				@Valid @RequestPart("data") CreateStudentProfileRequestDto dto,
				@RequestPart(value = "image", required = false)
				@Parameter(description = "Optional new profile image (replaces existing)")
				MultipartFile image
		) {
			CreateStudentProfileResponseDto data = profileService.updateStudentProfile(id, dto, image);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Student profile updated successfully",
					HttpStatus.OK.value(),
					data
			));
		}
		
		@Operation(summary = "Delete a student profile", description = "Deletes a student profile by ID and removes the image from Cloudinary")
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Student profile deleted successfully"),
				@ApiResponse(responseCode = "404", description = "Profile not found", content = @Content)
		})
		@DeleteMapping("/student/{id}")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<Void>> deleteStudentProfile(
				@PathVariable UUID id
		) {
			profileService.deleteStudentProfile(id);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Student profile deleted successfully",
					HttpStatus.OK.value(),
					null
			));
		}
		
		@Operation(summary = "Count all student profiles", description = "Returns the total number of student profiles in the system")
		@ApiResponse(responseCode = "200", description = "Student profile count returned successfully")
		@GetMapping("/student/count")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<Long>> countStudentProfiles() {
			long count = profileService.countStudentProfiles();
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Student profile count retrieved successfully",
					HttpStatus.OK.value(),
					count
			));
		}
		
		@Operation(summary = "Search student profiles", description = "Search and filter student profiles by keyword and/or specific fields with pagination")
		@ApiResponse(responseCode = "200", description = "Student profile search results returned successfully")
		@GetMapping("/student/search")
		public ResponseEntity<CustomSuccessResponseMessage<Page<CreateStudentProfileResponseDto>>> searchStudentProfiles(
				@RequestParam(required = false) @Parameter(description = "Global keyword — searches name, email, city, country, phone") String keyword,
				@RequestParam(required = false) @Parameter(description = "Filter by full name")   String fullName,
				@RequestParam(required = false) @Parameter(description = "Filter by email")       String email,
				@RequestParam(required = false) @Parameter(description = "Filter by city")        String city,
				@RequestParam(required = false) @Parameter(description = "Filter by country")     String country,
				@RequestParam(required = false) @Parameter(description = "Filter by postal code") String postalCode,
				@RequestParam(required = false) @Parameter(description = "Filter by gender")      GenderType gender,
				@RequestParam(required = false) @Parameter(description = "Filter by phone")       String phone,
				@PageableDefault(size = 10, sort = "fullName") Pageable pageable
		) {
			Page<CreateStudentProfileResponseDto> data = profileService.searchStudentProfiles(
					keyword, fullName, email, city, country, postalCode, gender, phone, pageable
			);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Student profile search completed successfully",
					HttpStatus.OK.value(),
					data
			));
		}
		
		// ─── Staff Endpoints ─────────────────────────────────────────────────────────
		
		@Operation(summary = "Create a staff member profile", description = "Creates a new staff member profile with an optional profile image uploaded to Cloudinary")
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "Staff profile created successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "400", description = "Validation error or duplicate email", content = @Content),
				@ApiResponse(responseCode = "500", description = "Internal server error",               content = @Content)
		})
		@PostMapping(value = "/staff", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		@ResponseStatus(HttpStatus.CREATED)
		public ResponseEntity<CustomSuccessResponseMessage<CreateStaffMemberProfileResponseDto>> createStaffProfile(
				@Valid @RequestPart("data") CreateStaffMemberProfileRequestDto dto,
				@RequestPart(value = "image", required = false)
				@Parameter(description = "Optional profile image (JPEG, PNG, WEBP, GIF — max 5MB)")
				MultipartFile image
		) {
			CreateStaffMemberProfileResponseDto data = profileService.createStaffProfile(dto, image);
			return ResponseEntity.status(HttpStatus.CREATED).body(new CustomSuccessResponseMessage<>(
					"Staff member profile created successfully",
					HttpStatus.CREATED.value(),
					data
			));
		}
		
		@Operation(summary = "Fetch all staff member profiles", description = "Returns a paginated list of all staff member profiles")
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Staff profiles fetched successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "500", description = "Internal server error", content = @Content)
		})
		@GetMapping("/staff")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<Page<CreateStaffMemberProfileResponseDto>>> fetchStaffProfiles(
				@PageableDefault(size = 10, sort = "fullName") Pageable pageable
		) {
			Page<CreateStaffMemberProfileResponseDto> data = profileService.fetchStaffProfiles(pageable);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Staff member profiles fetched successfully",
					HttpStatus.OK.value(),
					data
			));
		}
		
		@Operation(summary = "Update a staff member profile", description = "Updates an existing staff member profile by ID with an optional new profile image")
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Staff profile updated successfully",
						content = @Content(schema = @Schema(implementation = CustomSuccessResponseMessage.class))),
				@ApiResponse(responseCode = "404", description = "Profile not found",  content = @Content),
				@ApiResponse(responseCode = "400", description = "Validation error",   content = @Content)
		})
		@PutMapping(value = "/staff/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<CreateStaffMemberProfileResponseDto>> updateStaffProfile(
				@PathVariable UUID id,
				@Valid @RequestPart("data") CreateStaffMemberProfileRequestDto dto,
				@RequestPart(value = "image", required = false)
				@Parameter(description = "Optional new profile image (replaces existing)")
				MultipartFile image
		) {
			CreateStaffMemberProfileResponseDto data = profileService.updateStaffProfile(id, dto, image);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Staff member profile updated successfully",
					HttpStatus.OK.value(),
					data
			));
		}
		
		@Operation(summary = "Delete a staff member profile", description = "Deletes a staff member profile by ID and removes the image from Cloudinary")
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Staff profile deleted successfully"),
				@ApiResponse(responseCode = "404", description = "Profile not found", content = @Content)
		})
		@DeleteMapping("/staff/{id}")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<Void>> deleteStaffProfile(
				@PathVariable UUID id
		) {
			profileService.deleteStaffProfile(id);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Staff member profile deleted successfully",
					HttpStatus.OK.value(),
					null
			));
		}
		
		@Operation(summary = "Count all staff member profiles", description = "Returns the total number of staff member profiles in the system")
		@ApiResponse(responseCode = "200", description = "Staff profile count returned successfully")
		@GetMapping("/staff/count")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<Long>> countStaffProfiles() {
			long count = profileService.countStaffProfiles();
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Staff member profile count retrieved successfully",
					HttpStatus.OK.value(),
					count
			));
		}
		
		@Operation(summary = "Search staff member profiles", description = "Search and filter staff profiles by keyword and/or specific fields with pagination")
		@ApiResponse(responseCode = "200", description = "Staff profile search results returned successfully")
		@GetMapping("/staff/search")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<Page<CreateStaffMemberProfileResponseDto>>> searchStaffProfiles(
				@RequestParam(required = false) @Parameter(description = "Global keyword — searches name, email, city, country, phone") String keyword,
				@RequestParam(required = false) @Parameter(description = "Filter by full name")   String fullName,
				@RequestParam(required = false) @Parameter(description = "Filter by email")       String email,
				@RequestParam(required = false) @Parameter(description = "Filter by city")        String city,
				@RequestParam(required = false) @Parameter(description = "Filter by country")     String country,
				@RequestParam(required = false) @Parameter(description = "Filter by postal code") String postalCode,
				@RequestParam(required = false) @Parameter(description = "Filter by gender")      GenderType gender,
				@RequestParam(required = false) @Parameter(description = "Filter by phone")       String phone,
				@PageableDefault(size = 10, sort = "fullName") Pageable pageable
		) {
			Page<CreateStaffMemberProfileResponseDto> data = profileService.searchStaffProfiles(
					keyword, fullName, email, city, country, postalCode, gender, phone, pageable
			);
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Staff member profile search completed successfully",
					HttpStatus.OK.value(),
					data
			));
		}
}