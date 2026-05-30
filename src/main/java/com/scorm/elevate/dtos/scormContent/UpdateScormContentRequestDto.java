package com.scorm.elevate.dtos.scormContent;

import com.scorm.elevate.enums.*;
import org.springframework.web.multipart.MultipartFile;

public record UpdateScormContentRequestDto(
		
		String title,
		String description,
		Integer packageVersion,
		ScormVersionType scormVersion,
		CategoryType category,
		DifficultyType difficulty,
		Long estimatedDuration,
		String tags,
		MultipartFile uploadPackages,
		String authorName,
		String organization,
		LanguageType language,
		String keywords,
		ContentVisibilityType visibility,
		MultipartFile thumbnail,
		ScormStatus status

) {}
