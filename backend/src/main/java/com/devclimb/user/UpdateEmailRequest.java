package com.devclimb.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Yêu cầu đổi email của người dùng hiện tại, đồng bộ giữa Firebase Auth và DB.
public record UpdateEmailRequest(
		@NotBlank(message = "Email is required.")
		@Email(message = "Enter a valid email address.")
		@Size(max = 50, message = "Email must be at most 50 characters.")
		String email) {
}
