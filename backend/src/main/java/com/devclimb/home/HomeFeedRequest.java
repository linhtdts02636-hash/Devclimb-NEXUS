package com.devclimb.home;

import java.util.List;

// Yêu cầu lấy batch đề xuất cho trang Home; frontend gửi seed, kích thước batch và danh sách id đã xem để backend loại trừ.
public record HomeFeedRequest(
		String seed,
		List<Integer> seenPostIds,
		List<Integer> seenPuzzleIds,
		List<Integer> seenUserIds,
		List<Integer> seenCommunityIds,
		Integer batchSize,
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

	// Kẹp kích thước batch trong khoảng hợp lệ để tránh truy vấn quá tải Neo4j/PostgreSQL.
	public int safeBatchSize(int defaultSize, int maxSize) {
		if (batchSize == null) {
			return defaultSize;
		}
		return Math.max(1, Math.min(batchSize, maxSize));
	}

	public boolean isDebug() {
		return Boolean.TRUE.equals(debug);
	}
}
