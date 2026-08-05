package com.scorm.elevate.dtos.xapiAnalytics;

import java.util.UUID;

/** One row of the cross-package overview: how a single package is performing. */
public record PackageQualitySummaryDto(
		UUID scormContentId,
		String title,
		long learners,
		long completions,
		int completionRate,
		long passes,
		int passRate,
		Integer averageScore,
		int questionsTracked,
		/** The question most learners get wrong (null when no quiz data yet). */
		String worstQuestionName,
		Integer worstQuestionPercent,
		/** The lesson after which the most learners stop (null when no lesson data yet). */
		String biggestDropLessonName,
		Integer biggestDropPercent
) {}
