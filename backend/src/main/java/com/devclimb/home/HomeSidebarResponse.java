package com.devclimb.home;

import java.time.Instant;
import java.util.List;

// Dữ liệu thanh bên phải trang Home: cuộc thi sắp tới và thẻ puzzle/bài viết thịnh hành.
public record HomeSidebarResponse(
		List<MinimizedContestDTO> upcomingContests,
		List<TagCountDTO> trendingPuzzleTags,
		List<TagCountDTO> trendingPostTags) {

	public record MinimizedContestDTO(
			Integer id,
			String title,
			String status,
			Instant startTime,
			Instant endTime,
			String image) {
	}

	public record TagCountDTO(
			String label,
			long count) {
	}
}
