package com.scorm.elevate.dtos.scormDraft;

public record ScormAssetUploadResponseDto(
		String url,
		String fileName,
		String mimeType,
		Long sizeBytes
) {}
