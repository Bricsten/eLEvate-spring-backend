package com.scorm.elevate.dtos.xapiAnalytics;

import java.util.List;
import java.util.UUID;

/** "Is my package good or bad" report, built from the xAPI statements a package emits. */
public record PackageQualityDto(
		UUID scormContentId,
		long learners,          // distinct registrations that launched the package
		long completions,       // distinct registrations that completed it
		int completionRate,     // completions / learners, %
		long passes,            // distinct registrations that completed with a pass
		int passRate,           // passes / completions, %
		Integer averageScore,   // average score of completions, 0..100, or null
		List<LessonFunnelDto> lessonFunnel,   // ordered by lesson; where learners drop off
		List<QuestionStatDto> questions,      // per-question correct %, worst first
		List<QuizStatDto> quizzes             // per-quiz pass rate, in quiz order
) {}
