package com.devclimb.admin;

import java.time.Instant;

public record AdminCommunityDTO(Integer id, String name, String imageUrl, boolean publicCommunity, boolean active,
		Instant createdAt, long memberCount, String ownerName, long activeWarns) {
}
