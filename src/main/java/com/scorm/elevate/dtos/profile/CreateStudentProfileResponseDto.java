package com.scorm.elevate.dtos.profile;

import com.scorm.elevate.enums.GenderType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Schema(description = "Response payload after successfully creating a student profile")
public record CreateStudentProfileResponseDto(
		
		@Schema(description = "Unique identifier of the profile", example = "550e8400-e29b-41d4-a716-446655440000")
		UUID id,
		
		@Schema(description = "URL of the student's profile image", example = "https://cdn.example.com/images/jane.png")
		String imageURL,
		
		@Schema(description = "Full name of the student", example = "Jane Smith")
		String fullName,
		
		@Schema(description = "Email address of the student", example = "jane.smith@school.com")
		String email,
		
		@Schema(description = "Residential address", example = "456 School Avenue")
		String address,
		
		@Schema(description = "Phone number", example = "+237698765432")
		String phoneNumber,
		
		@Schema(description = "Full name of the parent or guardian", example = "Mr. Robert Smith")
		String parentContactName,
		
		@Schema(description = "Email of the parent or guardian", example = "robert.smith@email.com")
		String parentContactEmail,
		
		@Schema(description = "Phone number of the parent or guardian", example = "+237677123456")
		String parentContactPhoneNumber,
		
		@Schema(description = "Gender of the student")
		GenderType gender,
		
		@Schema(description = "Bio or notes about the student", example = "Enthusiastic learner.")
		String description,
		
		@Schema(description = "List of hobbies", example = "[\"Football\", \"Drawing\"]")
		List<String> hobbies,
		
		@Schema(description = "List of skills", example = "[\"Python\", \"Mathematics\"]")
		List<String> skills,
		
		@Schema(description = "List of certifications", example = "[\"First Aid\", \"Chess Club\"]")
		List<String> certifications,
		
		@Schema(description = "Known allergies", example = "Dust")
		String allergies,
		
		@Schema(description = "Postal code", example = "BP5678")
		String postalCode,
		
		@Schema(description = "City of residence", example = "Douala")
		String city,
		
		@Schema(description = "Country of residence", example = "Cameroon")
		String country,
		
		@Schema(description = "Timestamp when the profile was created")
		Instant createdAt,
		
		@Schema(description = "Timestamp when the profile was last updated")
		Instant updatedAt

) {}