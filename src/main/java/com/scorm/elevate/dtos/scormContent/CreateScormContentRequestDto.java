
package com.scorm.elevate.dtos.scormContent;

import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.DifficultyType;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.enums.ScormVersionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

public record CreateScormContentRequestDto(
		
		@NotBlank(message = "Title is required")
		String title,
		
		@NotBlank(message = "Description is required")
		String description,
		
		@NotNull(message = "Package version is required")
		@Positive(message = "Package version must be a positive number")
		Integer packageVersion,
		
		@NotNull(message = "SCORM version is required")
		ScormVersionType scormVersion,
		
		@NotNull(message = "Category is required")
		CategoryType category,
		
		@NotNull(message = "Difficulty is required")
		DifficultyType difficulty,
		
		@NotNull(message = "Estimated duration is required")
		Long estimatedDuration,
		
		@NotBlank(message = "Tags are required")
		String tags,
		
		@NotNull(message = "Upload package is required")
		MultipartFile uploadPackages, // PDF, Excel, Video, Audio
		
		@NotBlank(message = "Author name is required")
		String authorName,
		
		@NotBlank(message = "Organization is required")
		String organization,
		
		@NotNull(message = "Language is required")
		LanguageType language,
		
		@NotBlank(message = "Keywords are required")
		String keywords,

		ContentVisibilityType visibility,
		
		@NotNull(message = "Thumbnail is required")
		MultipartFile thumbnail,

		UUID draftId

) {}
