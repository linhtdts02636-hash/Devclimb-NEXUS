package com.devclimb.announcement;

// Trả về tb cũ hơn liền kề theo thứ tự tạo để frontend biết tb nào sẽ thay thế sau khi xóa.
public record AnnouncementDeleteResult(Integer nextAnnouncementId) {
}
