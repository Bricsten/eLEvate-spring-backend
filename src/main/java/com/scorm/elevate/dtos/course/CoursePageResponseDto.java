package com.scorm.elevate.dtos.course;

import java.util.List;

public record CoursePageResponseDto(
		List<CreateCourseResponseDto> courses,
		int  currentPage,
		int  totalPages,
		long totalElements,
		int  pageSize
) {}