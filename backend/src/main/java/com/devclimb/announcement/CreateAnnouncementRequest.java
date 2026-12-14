package com.devclimb.announcement;

// published = false để lưu bản nháp; request cũ không gửi field này vẫn mặc định publish ngay.
public record CreateAnnouncementRequest(String title, String content, AnnouncementType type, Boolean published) {

	public CreateAnnouncementRequest(String title, String content, AnnouncementType type) {
		this(title, content, type, true);
	}
}
