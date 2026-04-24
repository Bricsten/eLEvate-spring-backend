package com.scorm.elevate.dtos.profile;

import com.scorm.elevate.enums.GenderType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;

import java.util.List;

@Schema(description = "Request payload for creating a student profile")
public record CreateStudentProfileRequestDto(
		
		@Schema(description = "URL of the student's profile image", example = "https://cdn.example.com/images/jane.png")
		String imageURL,
		
		@NotBlank(message = "Full name is required")
		@Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
		@Schema(description = "Full name of the student", example = "Jane Smith", requiredMode = Schema.RequiredMode.REQUIRED)
		String fullName,
		
		@NotBlank(message = "Email is required")
		@Email(message = "Email must be a valid email address")
		@Schema(description = "Unique email address of the student", example = "jane.smith@school.com", requiredMode = Schema.RequiredMode.REQUIRED)
		String email,
		
		@Schema(description = "Residential address of the student", example = "456 School Avenue")
		String address,
		
		@Pattern(regexp = "^\\+?[0-9]{7,15}$", message = "Phone number must be valid")
		@Schema(description = "Student's phone number", example = "+237698765432")
		String phoneNumber,
		
		@NotBlank(message = "Parent/guardian contact name is required")
		@Schema(description = "Full name of the parent or guardian", example = "Mr. Robert Smith", requiredMode = Schema.RequiredMode.REQUIRED)
		String parentContactName,
		
		@NotBlank(message = "Parent/guardian contact email is required")
		@Email(message = "Parent contact email must be valid")
		@Schema(description = "Email of the parent or guardian", example = "robert.smith@email.com", requiredMode = Schema.RequiredMode.REQUIRED)
		String parentContactEmail,
		
		@Pattern(regexp = "^\\+?[0-9]{7,15}$", message = "Parent phone number must be valid")
		@Schema(description = "Phone number of the parent or guardian", example = "+237677123456")
		String parentContactPhoneNumber,
		
		@Schema(description = "Gender of the student")
		GenderType gender,
		
		@Size(max = 500, message = "Description must not exceed 500 characters")
		@Schema(description = "Short bio or notes about the student", example = "Enthusiastic learner interested in sciences.")
		String description,
		
		@Schema(description = "List of hobbies", example = "[\"Football\", \"Drawing\"]")
		List<String> hobbies,
		
		@Schema(description = "List of skills", example = "[\"Python\", \"Mathematics\"]")
		List<String> skills,
		
		@Schema(description = "List of certifications", example = "[\"First Aid\", \"Chess Club\"]")
		List<String> certifications,
		
		@Schema(description = "Known allergies of the student", example = "Dust")
		String allergies,
		
		@Pattern(regexp = "^[A-Z0-9]{3,10}$", message = "Postal code must be valid")
		@Schema(description = "Postal code", example = "BP5678")
		String postalCode,
		
		@Schema(description = "City of residence", example = "Douala")
		String city,
		
		@Schema(description = "Country of residence", example = "Cameroon")
		String country

) {}