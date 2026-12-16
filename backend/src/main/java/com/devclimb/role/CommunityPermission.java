package com.devclimb.role;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

// perm_name lưu tên hằng số, nên đổi tên hằng số phải kèm migration dữ liệu. Để bảo vệ một tính năng mới, thêm một
// hằng số ở đây rồi gọi CommunityAccessService.requirePermission(...) ở điểm vào của tính năng đó.
public enum CommunityPermission {

	PIN_POSTS("Pin posts", "Pin and unpin posts at the top of the community."),
	REMOVE_CONTENT("Remove posts and comments", "Take down content that breaks the rules."),
	CREATE_PUZZLES("Create puzzles", "Add problems to the community library."),
	RUN_CONTESTS("Run contests", "Create and edit contests."),
	MANAGE_MEMBERS("Manage members", "Assign roles and remove members."),
	ATTACH_FILES("Attach files", "Attach non-image files to posts. Anyone can attach images."),
	COMMENT("Comment", "Comment on posts. Comments are not available yet."),
	WARN_MEMBERS("Warn members", "Issue warnings. Too many active warnings ban the member."),
	BAN_MEMBERS("Ban members", "Ban and unban members."),
	MENTION_EVERYONE("Mention everyone", "Mention @everyone and roles in posts. Anyone can mention a single member.");

	private final String label;
	private final String description;

	CommunityPermission(String label, String description) {
		this.label = label;
		this.description = description;
	}

	// Có bất kỳ quyền nào trong nhóm này thì được coi là người điều hành; thẻ Moderators trên trang cộng đồng liệt kê họ.
	public static final Set<CommunityPermission> MODERATION = Collections.unmodifiableSet(
			EnumSet.of(PIN_POSTS, REMOVE_CONTENT, MANAGE_MEMBERS, WARN_MEMBERS, BAN_MEMBERS));

	// Quyền được đặt cho vai trò mặc định. Vai trò này áp cho mọi thành viên nên không được chứa quyền điều hành,
	// nếu không ai tham gia cộng đồng cũng thành người điều hành.
	public static final Set<CommunityPermission> ALLOWED_FOR_DEFAULT_ROLE = Collections.unmodifiableSet(
			EnumSet.of(CREATE_PUZZLES, RUN_CONTESTS, ATTACH_FILES, COMMENT, MENTION_EVERYONE));

	public static List<String> namesOf(Collection<CommunityPermission> permissions) {
		return permissions.stream().sorted().map(Enum::name).toList();
	}

	public String getLabel() {
		return label;
	}

	public String getDescription() {
		return description;
	}
}
