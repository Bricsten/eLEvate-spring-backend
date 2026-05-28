package com.scorm.elevate.dtos.scormDraft;

import java.util.List;

public record ScormDraftQuizRequestDto(
		String title,
		String description,
		Integer passingScore,
		Boolean shuffleQuestions,
		Integer orderIndex,
		List<ScormDraftQuizQuestionRequestDto> questions
) {}
