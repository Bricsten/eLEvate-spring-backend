package com.scorm.elevate.dtos.announcement;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/** What to say, and who to say it to. */
public record SendAnnouncementRequestDto(
		@NotBlank(message = "A title is required")
		@Size(max = 200, message = "A title can be at most 200 characters")
		String title,

		@NotBlank(message = "A message is required")
		@Size(max = 5_000, message = "A message can be at most 5,000 characters")
		String body,

		/** Null sends to every learner; set sends to the learners on that course. */
		UUID courseId
) {}
