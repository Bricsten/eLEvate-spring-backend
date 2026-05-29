package com.scorm.elevate.dtos.scormContent;

import java.util.List;

public record BulkScormImportResponseDto(
		int total,
		int successful,
		int failed,
		List<BulkScormImportItemResponseDto> items
) {}
