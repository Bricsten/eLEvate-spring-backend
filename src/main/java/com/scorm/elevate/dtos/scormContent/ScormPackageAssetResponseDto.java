package com.scorm.elevate.dtos.scormContent;

public record ScormPackageAssetResponseDto(
		byte[] content,
		String contentType,
		String fileName
) {}
