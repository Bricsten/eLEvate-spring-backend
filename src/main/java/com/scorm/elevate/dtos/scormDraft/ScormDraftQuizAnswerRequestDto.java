package com.scorm.elevate.dtos.scormDraft;

public record ScormDraftQuizAnswerRequestDto(
		String answerText,
		Boolean correct,
		Integer orderIndex
) {}
