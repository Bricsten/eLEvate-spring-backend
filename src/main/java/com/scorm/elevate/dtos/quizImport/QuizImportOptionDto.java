package com.scorm.elevate.dtos.quizImport;

/** A single answer option parsed from an imported quiz. */
public record QuizImportOptionDto(
		String text,
		boolean correct
) {}
