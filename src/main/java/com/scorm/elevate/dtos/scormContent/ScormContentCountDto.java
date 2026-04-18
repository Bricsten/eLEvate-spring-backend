package com.scorm.elevate.dtos.scormContent;

public record ScormContentCountDto(
		long total,
		long draft,
		long published,
		long archived
) {}