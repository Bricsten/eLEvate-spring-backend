package com.scorm.elevate.dtos.scormSession;

public record UpdateScormSessionProgressRequestDto(
		Integer progress,
		String completionStatus,
		String successStatus,
		Integer score,
		String location,
		String suspendData,
		Long durationSeconds
) {}
