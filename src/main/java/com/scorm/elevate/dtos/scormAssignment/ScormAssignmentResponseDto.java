package com.scorm.elevate.dtos.scormAssignment;

import com.scorm.elevate.enums.CourseAssignmentStatus;
import com.scorm.elevate.enums.ScormVersionType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ScormAssignmentResponseDto(
		UUID id,
		UUID scormContentId,
		String scormTitle,
		String scormDescription,
		Integer packageVersion,
		ScormVersionType scormVersion,
		String scormCategory,
		String scormThumbnail,
		Long estimatedDuration,
		UUID learnerId,
		String learnerName,
		String learnerEmail,
		UUID assignedById,
		String assignedByName,
		LocalDate dueDate,
		Boolean canDownload,
		Boolean accessRevoked,
		CourseAssignmentStatus status,
		Integer progress,
		Instant completedAt,
		Instant createdAt,
		Instant updatedAt
) {}
