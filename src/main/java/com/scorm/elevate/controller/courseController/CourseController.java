package com.scorm.elevate.controller.courseController;
import com.scorm.elevate.config.customSuccessResponseMessage.CustomSuccessResponseMessage;
import com.scorm.elevate.dtos.course.*;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.exception.badRequestException.BadRequestException;
import com.scorm.elevate.service.courseService.CourseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/${api.version}/courses")
@RequiredArgsConstructor
@Tag(name = "Course Management Endpoints", description = "Endpoints for creating, managing and searching courses")
public class CourseController {

		private final CourseService courseService;

		@Operation(summary = "Create a new course",
				description = "Creates a course with video/audio and document uploads. Stores files on Cloudinary and locally.")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@PostMapping(value = "/add-course", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<CreateCourseResponseDto>> createCourse(
				@Valid @ModelAttribute CreateCourseRequestDto dto,
				@RequestPart("uploadVideo") MultipartFile uploadVideo,
				@RequestPart("uploadQuiz") MultipartFile uploadQuiz
		) {
			CreateCourseResponseDto response = courseService.createCourse(dto, uploadVideo, uploadQuiz);
			return ResponseEntity.status(HttpStatus.CREATED).body(
					new CustomSuccessResponseMessage<>("Course created successfully", 201, response)
			);
		}

		@Operation(summary = "Bulk create courses", description = "Upload up to 50 courses at once.")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		@PostMapping(value = "/bulk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		public ResponseEntity<CustomSuccessResponseMessage<List<CreateCourseResponseDto>>> bulkCreateCourses(
				@RequestPart("courses") @Valid List<CreateCourseRequestDto> dtos,
				@RequestPart("uploadVideos") List<MultipartFile> uploadVideos,
				@RequestPart("uploadQuizzes") List<MultipartFile> uploadQuizzes
		) {
			if (dtos.size() != uploadVideos.size() || dtos.size() != uploadQuizzes.size()) {
				throw new BadRequestException(
						String.format(
								"Mismatch: courses=%d, uploadVideos=%d, uploadQuizzes=%d — all three lists must have equal size",
								dtos.size(), uploadVideos.size(), uploadQuizzes.size()
						)
				);
			}
			
			List<CreateCourseResponseDto> response = courseService.bulkCreateCourses(dtos, uploadVideos, uploadQuizzes);
			return ResponseEntity.status(HttpStatus.CREATED).body(
					new CustomSuccessResponseMessage<>("Bulk course upload completed", 201, response)
			);
		}
		
		@Operation(summary = "Fetch all courses", description = "Returns all courses without pagination.")
		@GetMapping
		public ResponseEntity<CustomSuccessResponseMessage<List<CreateCourseResponseDto>>> fetchAllCourses() {
			List<CreateCourseResponseDto> response = courseService.fetchAllCourses();
			return ResponseEntity.ok().cacheControl ( CacheControl.maxAge ( 5, TimeUnit.MINUTES).cachePublic () )
					       .body ( new CustomSuccessResponseMessage<>("Courses fetched successfully", 200, response) );
		}
		
		@Operation(summary = "Fetch a course by ID")
		@GetMapping("/{id}")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<CreateCourseResponseDto>> fetchCourseById(
				@PathVariable UUID id
		) {
			CreateCourseResponseDto response = courseService.fetchCourseById(id);
			return ResponseEntity.ok()
					       .cacheControl ( CacheControl.maxAge ( 1, TimeUnit.MINUTES).cachePublic () )
					       .body ( new CustomSuccessResponseMessage<>("Course fetched successfully", 200, response) );
		}
		
		@Operation(summary = "Update a course", description = "Partially updates course fields and/or replaces uploaded files.")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@PatchMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<CreateCourseResponseDto>> updateCourse(
				@PathVariable UUID id,
				@Valid @ModelAttribute UpdateCourseRequestDto dto
		) {
			CreateCourseResponseDto response = courseService.updateCourse(id, dto);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Course updated successfully", 200, response)
			);
		}
		
		@Operation(summary = "Delete a course", description = "Deletes a course and removes all associated files from Cloudinary and local storage.")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		@DeleteMapping("/{id}")
		@ResponseStatus(HttpStatus.NO_CONTENT)
		public ResponseEntity<CustomSuccessResponseMessage<Void>> deleteCourse(
				@PathVariable UUID id
		) {
			courseService.deleteCourse(id);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Course deleted successfully", 204, null)
			);
		}
		
		@Operation(
				summary     = "Delete a course upload package",
				description = "Deletes either the 'video' or 'quiz' package from a course. Pass packageType as 'video' or 'quiz'."
		)
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'TEACHER')")
		@DeleteMapping("/{id}/package/{packageType}")
		@ResponseStatus(HttpStatus.NO_CONTENT)
		public ResponseEntity<CustomSuccessResponseMessage<CreateCourseResponseDto>> deleteUploadPackage(
				@PathVariable UUID   id,
				@PathVariable String packageType
		) {
			CreateCourseResponseDto response = courseService.deleteUploadPackage(id, packageType);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>(
							packageType + " package deleted successfully", 204, response
					)
			);
		}
		
		@Operation(summary = "Search and filter courses", description = "Supports keyword search, category/language filtering, sorting and pagination.")
		@GetMapping("/search")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<CoursePageResponseDto>> searchCourses(
				@Parameter(description = "Keyword to search in title or description")
				@RequestParam(required = false) String keyword,
				
				@Parameter(description = "Filter by category")
				@RequestParam(required = false) CategoryType category,
				
				@Parameter(description = "Filter by language")
				@RequestParam(required = false) LanguageType language,
				
				@RequestParam(defaultValue = "0")          int    page,
				@RequestParam(defaultValue = "10")         int    size,
				@RequestParam(defaultValue = "createdAt")  String sortBy,
				@RequestParam(defaultValue = "desc")       String sortDir
		) {
			CourseSearchRequestDto req = new CourseSearchRequestDto(
					keyword, category, language, page, size, sortBy, sortDir
			);
			CoursePageResponseDto response = courseService.searchCourses(req);
			return ResponseEntity.ok(
					new CustomSuccessResponseMessage<>("Courses fetched successfully", 200, response)
			);
		}
		
		@Operation(summary = "Count total courses")
		@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
		@GetMapping("/count")
		@ResponseStatus(HttpStatus.OK)
		public ResponseEntity<CustomSuccessResponseMessage<Long>> countCourses() {
			long count = courseService.countCourses();
			return ResponseEntity.ok()
					       .cacheControl ( CacheControl.maxAge ( 1, TimeUnit.MINUTES ) )
					       .body ( new CustomSuccessResponseMessage<>("Total course count fetched", 200, count) );
		}
}