package com.devclimb.announcement;

// Chỉ cho sửa nội dung hiển thị; tác giả và thời gian tạo do backend giữ nguyên.
public record UpdateAnnouncementRequest(String title, String content, AnnouncementType type) {
}
