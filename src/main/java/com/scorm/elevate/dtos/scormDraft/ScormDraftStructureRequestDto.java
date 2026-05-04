package com.scorm.elevate.dtos.scormDraft;

import java.util.List;

public record ScormDraftStructureRequestDto(
		List<ScormDraftLessonRequestDto> lessons,
		List<ScormDraftQuizRequestDto> quizzes,
		List<ScormDraftAssetRequestDto> assets
) {}
