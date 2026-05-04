package com.scorm.elevate.dtos.scormContent;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

public record BulkScormContentRequestDto(
		
		@NotNull(message = "Titles are required")
		List<String> titles,
		
		@NotNull(message = "Descriptions are required")
		List<String> descriptions,
		
		@NotNull(message = "Package versions are required")
		List<Integer> packageVersions,
		
		@NotNull(message = "SCORM versions are required")
		List<String> scormVersions,
		
		@NotNull(message = "Categories are required")
		List<String> categories,
		
		@NotNull(message = "Difficulties are required")
		List<String> difficulties,
		
		@NotNull(message = "Estimated durations are required")
		List<Long> estimatedDurations,
		
		@NotNull(message = "Tags are required")
		List<String> tags,
		
		@NotNull(message = "Upload packages are required")
		@Size(max = 20, message = "Maximum 20 packages allowed per request")
		List<MultipartFile> uploadPackages,
		
		@NotNull(message = "Author names are required")
		List<String> authorNames,
		
		@NotNull(message = "Organizations are required")
		List<String> organizations,
		
		@NotNull(message = "Languages are required")
		List<String> languages,
		
		@NotNull(message = "Keywords are required")
		List<String> keywords,
		
		@NotNull(message = "Thumbnails are required")
		List<MultipartFile> thumbnails
) {}
