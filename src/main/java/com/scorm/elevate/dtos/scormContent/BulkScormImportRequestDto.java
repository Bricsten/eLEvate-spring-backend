package com.scorm.elevate.dtos.scormContent;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public record BulkScormImportRequestDto(

		@NotNull(message = "At least one SCORM package ZIP is required")
		@Size(min = 1, max = 20, message = "Maximum 20 packages allowed per request")
		List<MultipartFile> uploadPackages
) {}
