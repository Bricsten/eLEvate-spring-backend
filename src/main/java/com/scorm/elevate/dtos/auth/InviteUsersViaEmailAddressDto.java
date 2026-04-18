package com.scorm.elevate.dtos.auth;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
public record InviteUsersViaEmailAddressDto(
		@NotBlank(message = "Email list cannot be empty")
		List <@Email(message = "Invalid email address") String> emails
) {}
