package com.scorm.elevate.dtos.lookup;

import java.time.Instant;
import java.util.UUID;

public record DepartmentResponseDto(
		UUID id,
		String name,
		Instant createdAt,
		Instant updatedAt
) {}
