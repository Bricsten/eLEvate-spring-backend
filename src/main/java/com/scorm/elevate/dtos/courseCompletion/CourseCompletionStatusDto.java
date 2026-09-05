package com.scorm.elevate.dtos.courseCompletion;
import java.util.List;

/** Everything standing between a learner and their certificate. */
public record CourseCompletionStatusDto(
		boolean complete,
		boolean certificateIssued,
		int requirementsMet,
		int requirementsTotal,
		List<CompletionRequirementDto> requirements
) {}
