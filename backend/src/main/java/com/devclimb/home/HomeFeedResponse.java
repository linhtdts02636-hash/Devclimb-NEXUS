package com.devclimb.home;

import java.util.List;

import com.devclimb.community.CommunityDTO;
import com.devclimb.puzzle.PuzzleDTO;

// Kết quả trả về toàn bộ ứng viên đã được xếp hạng theo seed để frontend lưu vào cache.
public record HomeFeedResponse(
		String seed,
		List<HomePostItemDTO> posts,
		List<PuzzleDTO> puzzles,
		List<HomeUserSuggestionDTO> users,
		List<CommunityDTO> communities,
		boolean exhausted,
		RecommendationTraceDTO trace) {
}
