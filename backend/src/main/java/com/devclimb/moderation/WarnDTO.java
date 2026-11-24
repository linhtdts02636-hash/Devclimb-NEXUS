package com.devclimb.moderation;

import java.time.Instant;

// banned cho biết lần cảnh cáo này đã vượt giới hạn nên người bị cảnh cáo vừa bị ban.
// postId có thể null dù cảnh cáo từng gắn với bài, nếu bài đã bị xoá; postTitle vẫn còn.
public record WarnDTO(Integer id, Integer userId, Integer warnerId, String warnerName, String content,
		Instant startDate, Instant endDate, Integer postId, String postTitle, long activeWarns, int maxWarns,
		boolean banned) {

	public static WarnDTO of(CommunityWarn warn, String warnerName, long activeWarns, int maxWarns, boolean banned) {
		return new WarnDTO(warn.getId(), warn.getUserId(), warn.getWarnerId(), warnerName, warn.getContent(),
				warn.getStartDate(), warn.getEndDate(), warn.getPostId(), warn.getPostTitle(), activeWarns, maxWarns,
				banned);
	}

	public static WarnDTO of(CommunityWarn warn, String warnerName) {
		return of(warn, warnerName, 0, 0, false);
	}
}
