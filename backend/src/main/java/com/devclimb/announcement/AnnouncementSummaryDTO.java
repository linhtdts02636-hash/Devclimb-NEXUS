package com.devclimb.announcement;

import java.time.Instant;

import com.devclimb.post.AuthorDTO;

// Card trên trang lịch sử chỉ cần phần tóm tắt, không trả toàn bộ nội dung.
public record AnnouncementSummaryDTO(
		Integer id,
		String title,
		String summary,
		AnnouncementType type,
		AuthorDTO author,
		Instant createdAt,
		Instant updatedAt,
		boolean pinned,
		boolean published) {
}
