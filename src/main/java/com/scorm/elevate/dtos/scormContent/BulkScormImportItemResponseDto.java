package com.scorm.elevate.dtos.scormContent;

public record BulkScormImportItemResponseDto(
		String fileName,
		boolean success,
		String message,
		CreateScormContentResponseDto packageData
) {}
