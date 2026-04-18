package com.scorm.elevate.dtos.scormContent;

import java.util.List;

public record PagedResponseDto<T>(
		List<T> content,
		int page,
		int size,
		long totalElements,
		int totalPages,
		boolean isLast
) {}