package com.devclimb.notification;

import java.util.List;

// Nội dung một sự kiện cần thông báo. Nó chỉ chứa số id và chuỗi ngắn; người nhận cuối cùng (thành viên cộng đồng,
// người giữ vai trò, người đăng ký chuông) được bộ phân phối tra cứu khi xử lý.
public record NotificationEvent(
		NotificationKind kind,
		Integer actorId,
		List<Integer> recipientIds,
		List<Integer> excludedUserIds,
		boolean everyone,
		List<Integer> roleIds,
		boolean notifySubscribers,
		Integer communityId,
		Integer postId,
		Integer puzzleId,
		Integer contestId,
		String subject,
		List<Integer> excludedRoleIds) {

	public NotificationEvent {
		recipientIds = recipientIds == null ? List.of() : List.copyOf(recipientIds);
		excludedUserIds = excludedUserIds == null ? List.of() : List.copyOf(excludedUserIds);
		roleIds = roleIds == null ? List.of() : List.copyOf(roleIds);
		excludedRoleIds = excludedRoleIds == null ? List.of() : List.copyOf(excludedRoleIds);
	}

	// Loại thêm những người giữ các vai trò này khỏi danh sách người nhận (họ đã nhận thông báo khác cho cùng việc).
	public NotificationEvent withExcludedRoles(List<Integer> roleIdsToExclude) {
		return new NotificationEvent(kind, actorId, recipientIds, excludedUserIds, everyone, roleIds,
				notifySubscribers, communityId, postId, puzzleId, contestId, subject, roleIdsToExclude);
	}

	// Thông báo trực tiếp cho một nhóm người cụ thể (follow, cảnh cáo, ban, gỡ bài...).
	public static NotificationEvent toUsers(NotificationKind kind, Integer actorId, List<Integer> recipientIds,
			Integer communityId, Integer postId, String subject) {
		return new NotificationEvent(kind, actorId, recipientIds, List.of(), false, List.of(), false, communityId,
				postId, null, null, subject, List.of());
	}

	// Nội dung mới trong cộng đồng: gửi cho người đăng ký cộng đồng đó và người bật chuông tác giả.
	public static NotificationEvent toSubscribers(NotificationKind kind, Integer actorId,
			List<Integer> excludedUserIds, Integer communityId, Integer postId, Integer puzzleId, Integer contestId) {
		return new NotificationEvent(kind, actorId, List.of(), excludedUserIds, false, List.of(), true, communityId,
				postId, puzzleId, contestId, null, List.of());
	}

	// Gắn puzzle để thông báo dẫn tới trang thảo luận của puzzle thay vì trang bài trong cộng đồng.
	public NotificationEvent withPuzzle(Integer puzzleIdToLink) {
		return new NotificationEvent(kind, actorId, recipientIds, excludedUserIds, everyone, roleIds,
				notifySubscribers, communityId, postId, puzzleIdToLink, contestId, subject, excludedRoleIds);
	}

	// Nhắc tên trong bài: người cụ thể, @everyone hoặc vai trò.
	public static NotificationEvent mention(NotificationKind kind, Integer actorId, List<Integer> userIds,
			boolean everyone, List<Integer> roleIds, List<Integer> excludedUserIds, Integer communityId,
			Integer postId) {
		return new NotificationEvent(kind, actorId, userIds, excludedUserIds, everyone, roleIds, false, communityId,
				postId, null, null, null, List.of());
	}
}
