package com.scorm.elevate.dtos.profile;

import com.scorm.elevate.enums.GenderType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.util.List;

@Schema(description = "Request payload for creating a staff member profile")
public record CreateStaffMemberProfileRequestDto(
		
		@Schema(description = "URL of the staff member's profile image", example = "https://cdn.example.com/images/john.png")
		String imageURL,
		
		@NotBlank(message = "Full name is required")
		@Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
		@Schema(description = "Full name of the staff member", example = "John Doe", requiredMode = Schema.RequiredMode.REQUIRED)
		String fullName,
		
		@NotBlank(message = "Email is required")
		@Email(message = "Email must be a valid email address")
		@Schema(description = "Unique email address of the staff member", example = "john.doe@school.com", requiredMode = Schema.RequiredMode.REQUIRED)
		String email,
		
		@Schema(description = "Residential address of the staff member", example = "123 Main Street")
		String address,
		
		@Pattern(regexp = "^\\+?[0-9]{7,15}$", message = "Phone number must be valid")
		@Schema(description = "Phone number of the staff member", example = "+237612345678")
		String phoneNumber,
		
		@Schema(description = "Gender of the staff member")
		GenderType gender,
		
		@Size(max = 500, message = "Description must not exceed 500 characters")
		@Schema(description = "Short bio or description of the staff member", example = "Experienced mathematics teacher with 10 years of service.")
		String description,
		
		@Schema(description = "List of hobbies", example = "[\"Reading\", \"Cycling\"]")
		List<String> hobbies,
		
		@Schema(description = "List of professional skills", example = "[\"Java\", \"Spring Boot\"]")
		List<String> skills,
		
		@Schema(description = "List of certifications held", example = "[\"AWS Certified\", \"PMP\"]")
		List<String> certifications,
		
		@Schema(description = "Known allergies of the staff member", example = "Peanuts")
		String allergies,
		
		@Pattern(regexp = "^[A-Z0-9]{3,10}$", message = "Postal code must be valid")
		@Schema(description = "Postal code", example = "BP1234")
		String postalCode,
		
		@Schema(description = "City of residence", example = "Yaoundé")
		String city,
		
		@Schema(description = "Country of residence", example = "Cameroon")
		String country

) {}