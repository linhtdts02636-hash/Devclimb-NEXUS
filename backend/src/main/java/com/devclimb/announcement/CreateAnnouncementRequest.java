package com.devclimb.announcement;

public record CreateAnnouncementRequest(String title, String content, AnnouncementType type) {
}
