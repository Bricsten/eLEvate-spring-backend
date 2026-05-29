package com.scorm.elevate.dtos.scormDraft;

public record ScormDraftAssetRequestDto(
		String assetName,
		String mimeType,
		String assetUrl,
		Long assetSizeBytes,
		String description,
		Integer orderIndex
) {}
