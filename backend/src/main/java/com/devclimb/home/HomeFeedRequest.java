package com.devclimb.home;

import java.util.List;

// Yêu cầu lấy batch đề xuất cho trang Home; frontend gửi seed và danh sách id đã xem để backend loại trừ.
public record HomeFeedRequest(
		String seed,
		List<Integer> seenPostIds,
		List<Integer> seenPuzzleIds,
		List<Integer> seenUserIds,
		List<Integer> seenCommunityIds,
		Boolean debug) {

	public List<Integer> safeSeenPostIds() {
		return seenPostIds != null ? seenPostIds : List.of();
	}

	public List<Integer> safeSeenPuzzleIds() {
		return seenPuzzleIds != null ? seenPuzzleIds : List.of();
	}

	public List<Integer> safeSeenUserIds() {
		return seenUserIds != null ? seenUserIds : List.of();
	}

	public List<Integer> safeSeenCommunityIds() {
		return seenCommunityIds != null ? seenCommunityIds : List.of();
	}

	public boolean isDebug() {
		return Boolean.TRUE.equals(debug);
	}
}
