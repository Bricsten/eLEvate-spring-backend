package com.scorm.elevate.dtos.auth;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
public record InviteUsersViaEmailAddressDto(
		@NotNull (message = "Email list cannot be null")
		@NotEmpty (message = "Email list cannot be empty")
		List<@Email(message = "Invalid email address") String> emails
) {}
