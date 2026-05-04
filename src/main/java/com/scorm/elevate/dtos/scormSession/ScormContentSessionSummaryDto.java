package com.scorm.elevate.dtos.scormSession;

import java.util.List;
import java.util.UUID;

public record ScormContentSessionSummaryDto(
		UUID scormContentId,
		String packageTitle,
		long totalLaunches,
		long activeSessions,
		long completedSessions,
		long terminatedSessions,
		long failedSessions,
		int uniqueLearners,
		double averageScore,
		double averageProgress,
		List<ScormSessionSummaryItemDto> recentSessions
) {}
