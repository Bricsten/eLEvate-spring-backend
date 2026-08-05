package com.scorm.elevate.dtos.quizImport;

import java.util.List;

/** A single question parsed from an imported quiz (QTI). */
public record QuizImportQuestionDto(
		String prompt,
		List<QuizImportOptionDto> options,
		/** Text of the correct option (first correct one for multi-answer questions). */
		String correctAnswer
) {}
