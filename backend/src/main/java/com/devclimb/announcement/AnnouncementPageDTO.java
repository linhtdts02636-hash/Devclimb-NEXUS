package com.devclimb.announcement;

import java.util.List;

// pinnedCount để frontend chặn nút Pin khi đã đủ 5; backend vẫn kiểm tra lại lần cuối.
public record AnnouncementPageDTO(
		List<AnnouncementSummaryDTO> items,
		int page,
		int size,
		long total,
		boolean hasMore,
		long pinnedCount) {
}
