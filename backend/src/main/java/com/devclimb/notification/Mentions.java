package com.devclimb.notification;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Nội dung bài viết lưu mention dưới dạng thẻ: @[Tên](u:12) cho người, @[Vai trò](r:3) cho vai trò, @[everyone](e:0)
// cho cả cộng đồng. Giao diện đổi thẻ thành chip; backend đọc lại thẻ để biết ai được nhắc và kiểm tra quyền.
public record Mentions(Set<Integer> userIds, Set<Integer> roleIds, boolean everyone) {

	// Giới hạn để một bài không thể nhắc hàng trăm người cùng lúc.
	public static final int MAXIMUM_USER_MENTIONS = 20;

	private static final Pattern TOKEN = Pattern.compile("@\\[[^\\]]{1,50}\\]\\(([ure]):(\\d{1,9})\\)");

	public static Mentions parse(String content) {
		Set<Integer> userIds = new LinkedHashSet<>();
		Set<Integer> roleIds = new LinkedHashSet<>();
		boolean everyone = false;
		if (content != null) {
			Matcher matcher = TOKEN.matcher(content);
			while (matcher.find()) {
				switch (matcher.group(1)) {
					case "u" -> userIds.add(Integer.valueOf(matcher.group(2)));
					case "r" -> roleIds.add(Integer.valueOf(matcher.group(2)));
					default -> everyone = true;
				}
			}
		}
		return new Mentions(userIds, roleIds, everyone);
	}

	public boolean isEmpty() {
		return userIds.isEmpty() && roleIds.isEmpty() && !everyone;
	}

	// @everyone và vai trò cần quyền MENTION_EVERYONE; nhắc từng người thì ai là thành viên cũng được.
	public boolean needsBroadcastPermission() {
		return everyone || !roleIds.isEmpty();
	}

	public List<Integer> userIdList() {
		return List.copyOf(userIds);
	}

	public List<Integer> roleIdList() {
		return List.copyOf(roleIds);
	}
}
