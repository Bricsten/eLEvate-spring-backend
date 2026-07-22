package com.scorm.elevate.dtos.xapiAnalytics;

/** How many learners reached a given lesson — used to spot drop-off points. */
public record LessonFunnelDto(
		String lessonId,
		String lessonName,
		long reached,
		int reachedPercent
) {}
