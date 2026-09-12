package com.scorm.elevate.controller.courseController;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.course.*;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.service.courseService.CourseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Valid;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/${api.version}/courses")
@Tag(name = "Course Management Endpoints", description = "Endpoints for creating, managing and searching courses")
@RequiredArgsConstructor
public class CourseController {

		private final CourseService courseService;
		private final com.scorm.elevate.service.coursePackService.CoursePackService coursePackService;
		private final ObjectMapper  objectMapper;
		private final Validator validator;
		
		@Operation(
				summary     = "Create a new course",
				description = "Creates a course with all nested modules, quizzes and questions. " +
						              "Send courseData as a JSON string part. Media and quiz files are optional."
		)
		@ApiResponses ({
				@ApiResponse (responseCode = "201", description = "Course created successfully"),
				@ApiResponse(responseCode = "400", description = "Validation failed or bad request"),
				@ApiResponse(responseCode = "403", description = "Access denied"),
				@ApiResponse(responseCode = "404", description = "Teacher not found")
		})
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@PostMapping(value = "/add-course", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<CreateCourseResponseDto>> createCourse(
				@RequestPart("courseData")  String courseDataJson,
				@RequestPart(value = "uploadVideo", required = false) MultipartFile uploadVideo,
				@RequestPart(value = "uploadQuiz", required = false)  MultipartFile uploadQuiz
		) throws JsonProcessingException {
			
			CreateCourseRequestDto dto = objectMapper.readValue(courseDataJson, CreateCourseRequestDto.class);
			
			Set < ConstraintViolation <CreateCourseRequestDto> > violations = validator.validate(dto);
			if (!violations.isEmpty()) {
				String errors = violations.stream()
						                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
						                .collect( Collectors.joining(", "));
				throw new BadRequestException("Validation failed: " + errors);
			}
			
			CreateCourseResponseDto response = courseService.createCourse(dto, uploadVideo, uploadQuiz);
			return ResponseEntity.status(HttpStatus.CREATED).body(
					new CustomSuccessResponseMessage<>("Course created successfully", 201, response)
			);
		}

		@Operation(
				summary = "Upload course module media",
				description = "Uploads a module media file to storage and returns the stored URL."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Module media uploaded successfully"),
				@ApiResponse(responseCode = "400", description = "Invalid file type or upload failed"),
				@ApiResponse(responseCode = "403", description = "Access denied")
		})
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@PostMapping(value = "/module-media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<ModuleMediaUploadResponseDto>> uploadModuleMedia(
				@RequestPart("file") MultipartFile file
		) {
			ModuleMediaUploadResponseDto response = courseService.uploadModuleMedia(file);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Module media uploaded successfully", 200, response)
			);
		}

		@Operation(
				summary = "Upload course thumbnail",
				description = "Uploads a course thumbnail image to storage and returns the stored URL."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Thumbnail uploaded successfully"),
				@ApiResponse(responseCode = "400", description = "Invalid file type or upload failed"),
				@ApiResponse(responseCode = "403", description = "Access denied")
		})
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@PostMapping(value = "/thumbnail", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<CourseThumbnailUploadResponseDto>> uploadCourseThumbnail(
				@RequestPart("file") MultipartFile file
		) {
			CourseThumbnailUploadResponseDto response = courseService.uploadCourseThumbnail(file);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Course thumbnail uploaded successfully", 200, response)
			);
		}

		@Operation(
				summary     = "Bulk create courses",
				description = "Upload up to 50 courses at once. Send all courses as a single JSON array string in the 'courses' part, alongside lists of video and quiz files."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "Bulk courses created successfully"),
				@ApiResponse(responseCode = "400", description = "Validation failed or list size mismatch"),
				@ApiResponse(responseCode = "403", description = "Access denied")
		})
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@PostMapping(value = "/bulk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<List<CreateCourseResponseDto>>> bulkCreateCourses(
				@RequestPart("courses")       String                coursesJson,
				@RequestPart("uploadVideos")  List<MultipartFile>   uploadVideos,
				@RequestPart("uploadQuizzes") List<MultipartFile>   uploadQuizzes
		) {
			if (coursesJson == null || coursesJson.isBlank()) {
				throw new BadRequestException("Courses JSON must not be empty");
			}
			
			List<CreateCourseRequestDto> dtos;
			try {
				dtos = objectMapper.readValue(
						coursesJson,
						objectMapper.getTypeFactory().constructCollectionType(List.class, CreateCourseRequestDto.class)
				);
			} catch (JsonProcessingException e) {
				throw new BadRequestException("Invalid courses JSON array: " + e.getOriginalMessage());
			}
			
			if (dtos == null || dtos.isEmpty()) {
				throw new BadRequestException("Course list must not be empty");
			}
			
			if (dtos.size() > 50) {
				throw new BadRequestException("Cannot upload more than 50 courses at once");
			}
			
			if (dtos.size() != uploadVideos.size() || dtos.size() != uploadQuizzes.size()) {
				throw new BadRequestException(
						String.format(
								"Mismatch: courses=%d, uploadVideos=%d, uploadQuizzes=%d — all three must have equal size",
								dtos.size(), uploadVideos.size(), uploadQuizzes.size()
						)
				);
			}
			
			for (CreateCourseRequestDto dto : dtos) {
				Set<ConstraintViolation<CreateCourseRequestDto>> violations = validator.validate(dto);
				if (!violations.isEmpty()) {
					String errors = violations.stream()
							                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
							                .collect(Collectors.joining(", "));
					throw new BadRequestException("Validation failed for course '" + dto.title() + "': " + errors);
				}
			}
			
			List<CreateCourseResponseDto> response = courseService.bulkCreateCourses(dtos, uploadVideos, uploadQuizzes);
			return ResponseEntity.status(HttpStatus.CREATED).body(
					new CustomSuccessResponseMessage<>("Bulk course upload completed", 201, response)
			);
		}
		
		@Operation(summary = "Fetch all courses", description = "Returns all courses without pagination.")
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Courses fetched successfully")
		})
		@GetMapping
		public ResponseEntity<CustomSuccessResponseMessage<List<CreateCourseResponseDto>>> fetchAllCourses() {
			List<CreateCourseResponseDto> response = courseService.fetchAllCourses();
			return ResponseEntity.ok()
					       .cacheControl(CacheControl.maxAge(5, TimeUnit.MINUTES).cachePublic())
					       .body(new CustomSuccessResponseMessage<>("Courses fetched successfully", 200, response));
		}
		
		@Operation(summary = "Fetch a course by ID")
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Course fetched successfully"),
				@ApiResponse(responseCode = "404", description = "Course not found")
		})
		@GetMapping("/{id}")
		public ResponseEntity<CustomSuccessResponseMessage<CreateCourseResponseDto>> fetchCourseById(
				@PathVariable UUID id
		) {
			CreateCourseResponseDto response = courseService.fetchCourseById(id);
			return ResponseEntity.ok()
					       .cacheControl(CacheControl.maxAge(1, TimeUnit.MINUTES).cachePublic())
					       .body(new CustomSuccessResponseMessage<>("Course fetched successfully", 200, response));
		}
		
		@Operation(
				summary = "Copy a course",
				description = """
						Deep-copies a course with its modules, lessons, quizzes and questions.
						Courses in a series differ by a few lessons and share everything else,
						so rebuilding that by hand is the slowest part of authoring. The copy
						arrives private and without a due date.
						"""
		)
		@ApiResponses({
				@ApiResponse(responseCode = "201", description = "Copy created"),
				@ApiResponse(responseCode = "404", description = "Course not found")
		})
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@PostMapping("/{id}/duplicate")
		public ResponseEntity<CustomSuccessResponseMessage<CreateCourseResponseDto>> duplicateCourse(
				@PathVariable UUID id
		) {
			CreateCourseResponseDto data = courseService.duplicateCourse(id);
			return ResponseEntity.status(HttpStatus.CREATED).body(new CustomSuccessResponseMessage<>(
					"Copy created as a private course.", HttpStatus.CREATED.value(), data
			));
		}

		@Operation(
				summary = "Publish or unpublish a course",
				description = """
						Visibility is what decides whether learners can find a course in Explore
						and enrol themselves. It could previously only be changed by resubmitting
						the whole course as multipart form data, so there was no way to take a
						course back down.
						"""
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Visibility updated"),
				@ApiResponse(responseCode = "400", description = "Course has no modules to publish"),
				@ApiResponse(responseCode = "404", description = "Course not found")
		})
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@PatchMapping(value = "/{id}/visibility", consumes = MediaType.APPLICATION_JSON_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<CreateCourseResponseDto>> changeCourseVisibility(
				@PathVariable UUID id,
				@Valid @RequestBody CourseVisibilityUpdateRequestDto request
		) {
			CreateCourseResponseDto data = courseService.changeVisibility(id, request.visibility());

			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					request.visibility() == com.scorm.elevate.enums.ContentVisibilityType.PUBLIC
							? "Course published. Learners can now find and enrol in it."
							: "Course unpublished. It is no longer listed for learners.",
					HttpStatus.OK.value(),
					data
			));
		}

		@Operation(
				summary     = "Update a course",
				description = "Partially updates course fields and/or replaces uploaded files. " +
						              "Send courseData as a JSON string part alongside optional replacement files."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Course updated successfully"),
				@ApiResponse(responseCode = "400", description = "Validation failed or bad request"),
				@ApiResponse(responseCode = "403", description = "Access denied"),
				@ApiResponse(responseCode = "404", description = "Course not found")
		})
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@PatchMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<CreateCourseResponseDto>> updateCourse(
				@PathVariable UUID id,
				@RequestPart("courseData")                        String courseDataJson,
				@RequestPart(value = "uploadVideo", required = false) MultipartFile uploadVideo,
				@RequestPart(value = "uploadQuiz",  required = false) MultipartFile uploadQuiz
		) throws JsonProcessingException {
			
			UpdateCourseRequestDto dto = objectMapper.readValue(courseDataJson, UpdateCourseRequestDto.class);
			
			Set<ConstraintViolation<UpdateCourseRequestDto>> violations = validator.validate(dto);
			if (!violations.isEmpty()) {
				String errors = violations.stream()
						                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
						                .collect(Collectors.joining(", "));
				throw new BadRequestException("Validation failed: " + errors);
			}
			
			CreateCourseResponseDto response = courseService.updateCourse(id, dto);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Course updated successfully", 200, response)
			);
		}
		
		@Operation(
				summary     = "Delete a course",
				description = "Deletes a course and removes all associated files from storage."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Course deleted successfully"),
				@ApiResponse(responseCode = "403", description = "Access denied"),
				@ApiResponse(responseCode = "404", description = "Course not found")
		})
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		@DeleteMapping("/{id}")
		public ResponseEntity<CustomSuccessResponseMessage<Void>> deleteCourse(
				@PathVariable UUID id,
				/* Refused while learners are enrolled unless the caller says they mean
				   it, so a course with fifty people part-way through cannot be deleted
				   as quietly as an empty draft. */
				@RequestParam(defaultValue = "false") boolean force
		) {
			courseService.deleteCourse(id, force);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Course deleted successfully", 204, null)
			);
		}
		
		@Operation(
				summary     = "Delete a course upload package",
				description = "Deletes either the 'video' or 'quiz' package from a course."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Package deleted successfully"),
				@ApiResponse(responseCode = "400", description = "Invalid package type"),
				@ApiResponse(responseCode = "403", description = "Access denied"),
				@ApiResponse(responseCode = "404", description = "Course not found")
		})
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@DeleteMapping("/{id}/package/{packageType}")
		public ResponseEntity<CustomSuccessResponseMessage<CreateCourseResponseDto>> deleteUploadPackage(
				@PathVariable UUID   id,
				@PathVariable String packageType
		) {
			CreateCourseResponseDto response = courseService.deleteUploadPackage(id, packageType);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(packageType + " package deleted successfully", 200, response)
			);
		}
		
		@Operation(
				summary     = "Search and filter courses",
				description = "Supports keyword search, category/language filtering, sorting and pagination."
		)
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Courses fetched successfully")
		})
		@GetMapping("/search")
		public ResponseEntity<CustomSuccessResponseMessage<CoursePageResponseDto>> searchCourses(
				@Parameter(description = "Keyword to search in title or description")
				@RequestParam(required = false) String keyword,
				
				@Parameter(description = "Filter by category")
				@RequestParam(required = false) String category,
				
				@Parameter(description = "Filter by language")
				@RequestParam(required = false) LanguageType language,

				@Parameter(description = "Filter by visibility")
				@RequestParam(required = false) ContentVisibilityType visibility,
				
				@RequestParam(defaultValue = "0")         int    page,
				@RequestParam(defaultValue = "10")        int    size,
				@RequestParam(defaultValue = "createdAt") String sortBy,
				@RequestParam(defaultValue = "desc")      String sortDir
		) {
			CourseSearchRequestDto req = new CourseSearchRequestDto(
					keyword, category, language, visibility, page, size, sortBy, sortDir
			);
			CoursePageResponseDto response = courseService.searchCourses(req);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Courses fetched successfully", 200, response)
			);
		}
		
		@Operation(summary = "Count total courses")
		@ApiResponses({
				@ApiResponse(responseCode = "200", description = "Total course count fetched"),
				@ApiResponse(responseCode = "403", description = "Access denied")
		})
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		@GetMapping("/count")
		public ResponseEntity<CustomSuccessResponseMessage<Long>> countCourses() {
			long count = courseService.countCourses();
			return ResponseEntity.ok()
					       .cacheControl(CacheControl.maxAge(1, TimeUnit.MINUTES))
					       .body(new CustomSuccessResponseMessage<>("Total course count fetched", 200, count));
		}

		@Operation(
				summary = "Download the whole course as a zip",
				description = """
						Returns an archive of the course outline, each module and lesson's notes,
						and the media uploaded with them.
						
						Media is served from object storage, so a browser will not save it from a
						link -- the download attribute is honoured only same-origin, which is why
						the old control opened a video in a new tab instead. Zipping server-side
						also means the learner gets the whole course rather than one file at a time.
						"""
		)
		@GetMapping("/{courseId}/pack")
		@PreAuthorize("isAuthenticated()")
		public ResponseEntity<byte[]> downloadCoursePack(@PathVariable UUID courseId) {
			// Being signed in was the only requirement, so any learner could download
			// any course whether or not it had been shared with them.
			coursePackService.assertCurrentUserCanDownload(courseId);

			byte[] pack = coursePackService.buildPack(courseId);
			String filename = coursePackService.filenameFor(courseId);

			return ResponseEntity.ok()
					.contentType(MediaType.APPLICATION_OCTET_STREAM)
					.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
					.body(pack);
		}

		@Operation(
				summary = "Whether the signed-in user may download this course",
				description = """
						Asked by the player so a download control is only offered when it
						would work. The same rule refuses the pack endpoint, so the button and
						the answer cannot drift apart. Downloading is off unless the course
						allows it, or the learner has been granted an offline copy.
						"""
		)
		@GetMapping("/{courseId}/download-permission")
		@PreAuthorize("isAuthenticated()")
		public ResponseEntity<CustomSuccessResponseMessage<com.scorm.elevate.dtos.coursePack.DownloadPermissionDto>> downloadPermission(
				@PathVariable UUID courseId
		) {
			return ResponseEntity.ok(new CustomSuccessResponseMessage<>(
					"Download permission fetched successfully", 200, coursePackService.downloadPermission(courseId)
			));
		}
}
