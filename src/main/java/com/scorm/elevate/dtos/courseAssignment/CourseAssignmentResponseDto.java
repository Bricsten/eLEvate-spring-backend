package com.scorm.elevate.dtos.courseAssignment;

import com.scorm.elevate.enums.CourseAssignmentStatus;
import com.scorm.elevate.enums.CategoryType;
import com.scorm.elevate.enums.LanguageType;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record CourseAssignmentResponseDto(
		UUID id,
		UUID courseId,
		String courseTitle,
		String courseDescription,
		String courseCategory,
		LanguageType courseLanguage,
		Long estimatedDuration,
		String courseThumbnail,
		BigDecimal coursePrice,
		UUID learnerId,
		String learnerName,
		String learnerEmail,
		UUID assignedById,
		String assignedByName,
		LocalDate dueDate,
		Boolean accessRevoked,
		/** Whether this learner may take the course material offline. Off unless granted. */
		Boolean canDownload,
		CourseAssignmentStatus status,
		Integer progress,
		Instant completedAt,
		Instant createdAt,
		Instant updatedAt
) {}
