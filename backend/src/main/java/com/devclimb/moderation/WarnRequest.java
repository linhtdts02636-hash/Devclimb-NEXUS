package com.devclimb.moderation;

// durationDays để null nghĩa là dùng thời hạn mặc định; postId để null nghĩa là cảnh cáo không gắn với bài nào.
public record WarnRequest(String content, Integer durationDays, Integer postId) {

	public WarnRequest(String content, Integer durationDays) {
		this(content, durationDays, null);
	}
}
