package com.devclimb.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
		@NotBlank @Size(max = 50) String name,
		@Size(max = 160) String bio,
		String imageUrl,
		String bannerUrl) {
}
