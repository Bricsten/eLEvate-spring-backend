package com.scorm.elevate.dtos.scormDraft;

public record ScormDraftBlockRequestDto(
		String blockType,
		String title,
		String contentHtml,
		String assetUrl,
		Integer orderIndex
) {}
