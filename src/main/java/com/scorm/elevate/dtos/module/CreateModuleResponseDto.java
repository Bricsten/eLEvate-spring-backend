package com.scorm.elevate.dtos.module;

import com.scorm.elevate.dtos.question.CreateQuestionResponseDto;
import com.scorm.elevate.dtos.quiz.CreateQuizResponseDto;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record CreateModuleResponseDto(
		UUID id,
		String title,
		String description,
		String contentUrl,
		String uploadVideo,
		String mediaItemsJson,
		/** Empty for modules authored before lessons existed. */
		List<com.scorm.elevate.dtos.courseLesson.CourseLessonDto> lessons,
		List< CreateQuizResponseDto > quizzes,
		List< CreateQuestionResponseDto > questions,
		Instant createdAt,
		Instant updatedAt
) {}