package com.scorm.elevate.dtos.scormContent;

import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.DifficultyType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.enums.ScormStatus;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;

public record UpdateScormContentRequestDto(
		
		String title,
		String description,
		Integer packageVersion,
		String scormVersion,
		CategoryType category,
		DifficultyType difficulty,
		Long estimatedDuration,
		String tags,
		MultipartFile uploadPackages,
		String authorName,
		String organization,
		LanguageType language,
		String keywords,
		MultipartFile thumbnail,
		ScormStatus status

) {}