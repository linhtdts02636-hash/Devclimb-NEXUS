package com.devclimb.notification;

import java.time.Instant;

// kind được suy ra từ nội dung (xem NotificationKind.detect); null nếu là dòng cũ không nhận ra.
public record NotificationDTO(
		Integer id,
		String kind,
		String content,
		boolean important,
		boolean read,
		Instant createdAt,
		Integer actorId,
		String actorName,
		String actorImageUrl,
		Integer postId,
		Integer communityId,
		String communityName,
		Integer puzzleId,
		Integer contestId) {

	// Constructor cho truy vấn JPQL: kind chưa biết ở đây nên được gắn sau bằng withKind.
	public NotificationDTO(Integer id, String content, boolean important, boolean read, Instant createdAt,
			Integer actorId, String actorName, String actorImageUrl, Integer postId, Integer communityId,
			String communityName, Integer puzzleId, Integer contestId) {
		this(id, kindNameOf(content), content, important, read, createdAt, actorId, actorName, actorImageUrl, postId,
				communityId, communityName, puzzleId, contestId);
	}

	private static String kindNameOf(String content) {
		NotificationKind kind = NotificationKind.detect(content);
		return kind == null ? null : kind.name();
	}
}
