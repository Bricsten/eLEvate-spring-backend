package com.scorm.elevate.dtos.module;
import com.scorm.elevate.dtos.question.CreateQuestionRequestDto;
import com.scorm.elevate.dtos.quiz.CreateQuizRequestDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record CreateModuleRequestDto(
		
		@NotBlank(message = "Module title is required")
		String title,
		
		@NotBlank(message = "Module description is required")
		String description,
		
		String contentUrl,

		String uploadVideo,

		java.util.List<ModuleMediaItemDto> mediaItems,

		/**
		 * Lessons within this module. Optional: modules authored before lessons
		 * existed have none, and a course can still be built as a flat list of
		 * modules.
		 */
		@Valid
		List<com.scorm.elevate.dtos.courseLesson.CourseLessonDto> lessons,

		@Valid
		@NotEmpty(message = "Each module must have at least one quiz")
		List< CreateQuizRequestDto > quizzes,
		
		@Valid
		@NotEmpty(message = "Each module must have at least one question")
		List< CreateQuestionRequestDto > questions
) {}