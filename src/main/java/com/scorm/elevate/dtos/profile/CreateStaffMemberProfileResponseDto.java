package com.scorm.elevate.dtos.profile;

import com.scorm.elevate.enums.GenderType;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Schema(description = "Response payload after successfully creating a staff member profile")
public record CreateStaffMemberProfileResponseDto(
		
		@Schema(description = "Unique identifier of the profile", example = "550e8400-e29b-41d4-a716-446655440000")
		UUID id,
		
		@Schema(description = "URL of the staff member's profile image", example = "https://cdn.example.com/images/john.png")
		String imageURL,
		
		@Schema(description = "Full name of the staff member", example = "John Doe")
		String fullName,
		
		@Schema(description = "Email address of the staff member", example = "john.doe@school.com")
		String email,
		
		@Schema(description = "Residential address", example = "123 Main Street")
		String address,
		
		@Schema(description = "Phone number", example = "+237612345678")
		String phoneNumber,
		
		@Schema(description = "Gender of the staff member")
		GenderType gender,
		
		@Schema(description = "Bio or description", example = "Experienced mathematics teacher.")
		String description,
		
		@Schema(description = "List of hobbies", example = "[\"Reading\", \"Cycling\"]")
		List<String> hobbies,
		
		@Schema(description = "List of professional skills", example = "[\"Java\", \"Spring Boot\"]")
		List<String> skills,
		
		@Schema(description = "List of certifications", example = "[\"AWS Certified\", \"PMP\"]")
		List<String> certifications,
		
		@Schema(description = "Known allergies", example = "Peanuts")
		String allergies,
		
		@Schema(description = "Postal code", example = "BP1234")
		String postalCode,
		
		@Schema(description = "City of residence", example = "Yaoundé")
		String city,
		
		@Schema(description = "Country of residence", example = "Cameroon")
		String country,
		
		@Schema(description = "Timestamp when the profile was created")
		Instant createdAt,
		
		@Schema(description = "Timestamp when the profile was last updated")
		Instant updatedAt

) {}