package com.devclimb.announcement;

import java.time.Instant;

import com.devclimb.post.AuthorDTO;

public record AnnouncementDTO(
		Integer id,
		String title,
		String content,
		AnnouncementType type,
		AuthorDTO author,
		Instant createdAt,
		Instant updatedAt,
		boolean pinned,
		boolean published) {
}
