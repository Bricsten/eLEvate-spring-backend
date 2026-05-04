package com.scorm.elevate.dtos.scormDraft;

import java.util.List;

public record ScormDraftQuizQuestionRequestDto(
		String prompt,
		String questionType,
		String correctAnswer,
		Integer points,
		Integer orderIndex,
		List<ScormDraftQuizAnswerRequestDto> answers
) {}
