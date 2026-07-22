package com.scorm.elevate.dtos.assignment;

import java.util.List;

/** A learner's submission: a text answer and/or uploaded files (at least one required). */
public record SubmitAssignmentRequestDto(
		String answerText,
		List<AssignmentAttachmentDto> attachments
) {}
