package com.devclimb.admin;

import java.time.Instant;

public record AdminUserDTO(Integer id, String name, String email, String imageUrl, boolean admin, boolean active,
		Instant createdAt, long activeWarns) {
}
