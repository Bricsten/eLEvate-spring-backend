package com.scorm.elevate.dtos.scormContent;

import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.DifficultyType;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.enums.ScormStatus;

public record ScormContentFilterDto(
		
		String keyword,
		CategoryType category,
		DifficultyType difficulty,
		LanguageType language,
		ContentVisibilityType visibility,
		ScormStatus status,
		String sortBy,
		String sortDirection,
		int page,
		int size

		) {
		public ScormContentFilterDto {
			if (sortBy == null || sortBy.isBlank()) sortBy = "createdAt";
			if (sortDirection == null || sortDirection.isBlank()) sortDirection = "DESC";
			if (page < 0) page = 0;
			if (size <= 0) size = 10;
			if ( size > 100 ) size = 100;
		}
}
