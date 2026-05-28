package com.scorm.elevate.dtos.scormContent;

import com.scorm.elevate.enums.*;
import org.springframework.web.multipart.MultipartFile;

public record ImportScormContentRequestDto(
		MultipartFile uploadPackages,
		MultipartFile thumbnail,
		String title,
		String description,
		Integer packageVersion,
		ScormVersionType scormVersion,
		CategoryType category,
		DifficultyType difficulty,
		Long estimatedDuration,
		String tags,
		String authorName,
		String organization,
		LanguageType language,
		String keywords,
		ScormStatus status
) {}
