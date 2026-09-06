package com.scorm.elevate.dtos.backgroundJob;

import com.scorm.elevate.enums.ContentVisibilityType;
import com.scorm.elevate.enums.DifficultyType;
import com.scorm.elevate.enums.LanguageType;
import com.scorm.elevate.enums.ScormStatus;
import com.scorm.elevate.enums.ScormVersionType;

import java.util.UUID;

/**
 * Everything the worker needs to build a package once the request is gone.
 *
 * <p>The uploaded parts are referenced by their staged paths rather than carried
 * inline: a 200MB ZIP has no business round-tripping through a database column.
 */
public record ScormJobPayload(
		String title,
		String description,
		Integer packageVersion,
		ScormVersionType scormVersion,
		String category,
		DifficultyType difficulty,
		Long estimatedDuration,
		String tags,
		String authorName,
		String organization,
		LanguageType language,
		String keywords,
		ContentVisibilityType visibility,
		UUID draftId,

		/** Applied after creation when it differs from the created state. */
		ScormStatus targetStatus,

		String packagePath,
		String packageFilename,
		String packageContentType,

		String thumbnailPath,
		String thumbnailFilename,
		String thumbnailContentType
) {}
