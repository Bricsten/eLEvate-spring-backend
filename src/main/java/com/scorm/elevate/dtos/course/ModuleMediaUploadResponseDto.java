package com.scorm.elevate.dtos.course;

public record ModuleMediaUploadResponseDto(
		String url,
		String fileName,
		String mimeType,
		String storageType
) {}
