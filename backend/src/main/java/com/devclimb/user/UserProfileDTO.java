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
		int followersCount,
		boolean following,
		boolean admin) {

	public static UserProfileDTO from(User user, int followingCount, int followersCount) {
		return from(user, followingCount, followersCount, false);
	}

	public static UserProfileDTO from(User user, int followingCount, int followersCount, boolean following) {
		return new UserProfileDTO(user.getId(), user.getName(), user.getBio(), user.getImageUrl(),
				user.getBannerUrl(), user.getCreatedAt(), followingCount, followersCount, following, user.isAdmin());
	}
}
