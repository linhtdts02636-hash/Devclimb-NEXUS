package com.devclimb.user;

import java.time.Instant;

public record UserProfileDTO(
		Integer id,
		String name,
		String bio,
		String imageUrl,
		String bannerUrl,
		Instant joinedAt,
		int followingCount,
		int followersCount) {

	public static UserProfileDTO from(User user, int followingCount, int followersCount) {
		return new UserProfileDTO(user.getId(), user.getName(), user.getBiography(), user.getImageUrl(),
				user.getBannerUrl(), user.getCreatedAt(), followingCount, followersCount);
	}
}
