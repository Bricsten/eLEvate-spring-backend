package com.scorm.elevate.dtos.xapiAnalytics;

/** Per-quiz outcome, built from the quiz-level attempted / passed / failed statements. */
public record QuizStatDto(
        String quizId,
        String quizName,
        long attempts,   // times the quiz was opened (attempted)
        long passes,     // submissions that passed
        long fails,      // submissions that failed
        int passRate     // passes / (passes + fails), %
) {}
