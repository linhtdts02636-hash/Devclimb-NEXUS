package com.devclimb.announcement;

// Chỉ cho sửa nội dung hiển thị; tác giả và thời gian tạo do backend giữ nguyên.
// published = null nghĩa là giữ nguyên trạng thái publish hiện tại.
public record UpdateAnnouncementRequest(String title, String content, AnnouncementType type, Boolean published) {

	public UpdateAnnouncementRequest(String title, String content, AnnouncementType type) {
		this(title, content, type, null);
	}
}
