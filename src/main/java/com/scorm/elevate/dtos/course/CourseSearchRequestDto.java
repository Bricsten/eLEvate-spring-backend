package com.scorm.elevate.dtos.course;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.LanguageType;

public record CourseSearchRequestDto(
		String       keyword,
		CategoryType category,
		LanguageType language,
		ContentVisibilityType visibility,
		int          page,
		int          size,
		String       sortBy,
		String       sortDir
) {

public CourseSearchRequestDto {
	if (page    < 0)          page    = 0;
	if (size    <= 0)         size    = 10;
	if (sortBy  == null)      sortBy  = "createdAt";
	if (sortDir == null)      sortDir = "desc";
}
}
