package com.devclimb.notification;

import java.util.Arrays;
import java.util.List;

// Nhóm loại thông báo dùng cho tab lọc trong chuông. Mỗi nhóm là một tập NotificationKind, nhận ra qua cụm từ cố định.
public enum NotificationCategory {

	ACTIVITY(NotificationKind.MENTION, NotificationKind.MENTION_EVERYONE, NotificationKind.MENTION_ROLE,
			NotificationKind.COMMENT_REPLY, NotificationKind.COMMENT_MENTION, NotificationKind.FOLLOW,
			NotificationKind.POST_LIKES),
	CONTENT(NotificationKind.NEW_POST, NotificationKind.NEW_PUZZLE, NotificationKind.NEW_CONTEST),
	MODERATION(NotificationKind.WARNED, NotificationKind.BANNED, NotificationKind.UNBANNED,
			NotificationKind.CONTENT_REMOVED, NotificationKind.PLATFORM_WARNED, NotificationKind.PLATFORM_BANNED,
			NotificationKind.COMMUNITY_FROZEN);

	// Số cụm từ tối đa một nhóm có thể chứa; truy vấn JPQL có đúng chừng này tham số.
	public static final int MAXIMUM_PHRASES = 7;

	private final List<NotificationKind> kinds;

	NotificationCategory(NotificationKind... kinds) {
		this.kinds = List.of(kinds);
	}

	public List<String> phrases() {
		return kinds.stream().map(NotificationKind::getPhrase).toList();
	}

	public static NotificationCategory parse(String value) {
		return Arrays.stream(values()).filter(category -> category.name().equalsIgnoreCase(value.strip())).findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Unknown category"));
	}
}
