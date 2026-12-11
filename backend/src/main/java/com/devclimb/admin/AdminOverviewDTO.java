package com.devclimb.admin;

import java.util.List;

public record AdminOverviewDTO(long totalUsers, long newUsersLastWeek, long totalCommunities,
		long newCommunitiesLastWeek, long totalPosts, long totalComments, long totalSubmissions, long bannedUsers,
		long frozenCommunities, long activeWarns, List<WarnTypeCountDTO> warnsByType) {

	public record WarnTypeCountDTO(String type, long count) {
	}
}
