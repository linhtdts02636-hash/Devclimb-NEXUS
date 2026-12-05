package com.devclimb.home;

// Thông tin gợi ý người dùng cần theo dõi trên Home feed.
public record HomeUserSuggestionDTO(
		Integer id,
		String name,
		String imageUrl,
		int communityCount,
		int solvedCount,
		boolean followsViewer) {
}
