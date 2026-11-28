package com.devclimb.moderation;

import java.time.Instant;

// banned cho biết lần cảnh cáo này đã vượt giới hạn nên người bị cảnh cáo vừa bị ban.
// Bài gắn với cảnh cáo bị xoá ngay khi cảnh cáo được tạo, nên postId luôn null khi đọc lại; postTitle và postContent giữ bản chụp.
public record WarnDTO(Integer id, Integer userId, Integer warnerId, String warnerName, String content,
		Instant startDate, Instant endDate, Integer postId, String postTitle, String postContent, long activeWarns,
		int maxWarns, boolean banned) {

	public static WarnDTO of(CommunityWarn warn, String warnerName, long activeWarns, int maxWarns, boolean banned) {
		return new WarnDTO(warn.getId(), warn.getUserId(), warn.getWarnerId(), warnerName, warn.getContent(),
				warn.getStartDate(), warn.getEndDate(), warn.getPostId(), warn.getPostTitle(), warn.getPostContent(), activeWarns,
				maxWarns, banned);
	}

	public static WarnDTO of(CommunityWarn warn, String warnerName) {
		return of(warn, warnerName, 0, 0, false);
	}
}
