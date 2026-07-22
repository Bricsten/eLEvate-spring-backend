package com.scorm.elevate.dtos.quizImport;

import java.util.List;

/** Normalized quiz parsed from an uploaded file, used to prefill the course and SCORM quiz builders. */
public record QuizImportResponseDto(
		String title,
		Integer passingScore,
		int questionCount,
		List<QuizImportQuestionDto> questions
) {}
