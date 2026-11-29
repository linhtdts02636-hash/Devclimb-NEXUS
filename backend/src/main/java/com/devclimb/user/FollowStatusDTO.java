package com.devclimb.user;

public record FollowStatusDTO(
		boolean following,
		int followingCount,
		int followersCount) {
}
