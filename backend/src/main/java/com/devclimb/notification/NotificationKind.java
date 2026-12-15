package com.devclimb.notification;

import java.util.Arrays;
import java.util.function.BiFunction;

// Bảng notification không có cột loại: loại được nhận ra từ cụm từ cố định nằm trong nội dung. Vì vậy MỌI nội dung
// thông báo phải được tạo bằng message(...) ở đây, và không được đổi cụm từ sau khi đã phát hành (dòng cũ vẫn mang
// chữ cũ, bộ lọc và biểu tượng trên giao diện sẽ không nhận ra).
public enum NotificationKind {

	MENTION(" mentioned you in a post", false, (actor, subject) -> actor + " mentioned you in a post"),
	MENTION_EVERYONE(" mentioned everyone in a post", false,
			(actor, subject) -> actor + " mentioned everyone in a post"),
	MENTION_ROLE(" mentioned your role in a post", false, (actor, subject) -> actor + " mentioned your role in a post"),
	// Comment dùng cụm từ riêng để thông báo đúng ngữ cảnh, không đổi phrase của các loại cũ.
	COMMENT_REPLY(" replied to your comment", false, (actor, subject) -> actor + " replied to your comment"),
	COMMENT_MENTION(" mentioned you in a comment", false, (actor, subject) -> actor + " mentioned you in a comment"),
	FOLLOW(" started following you", false, (actor, subject) -> actor + " started following you"),
	POST_LIKES(" likes after 7 hours", false, (actor, subject) -> "Your post reached " + subject + " likes after 7 hours"),
	NEW_POST(" posted in c/", false, (actor, subject) -> actor + " posted in c/" + subject),
	NEW_PUZZLE(" added a puzzle in c/", false, (actor, subject) -> actor + " added a puzzle in c/" + subject),
	NEW_CONTEST(" created a contest in c/", false, (actor, subject) -> actor + " created a contest in c/" + subject),
	WARNED("You were warned in c/", true, (actor, subject) -> "You were warned in c/" + subject),
	BANNED("You were banned from c/", true, (actor, subject) -> "You were banned from c/" + subject),
	UNBANNED("You were unbanned from c/", false, (actor, subject) -> "You were unbanned from c/" + subject),
	CONTENT_REMOVED("Your post was removed by a moderator in c/", true,
			(actor, subject) -> "Your post was removed by a moderator in c/" + subject),
	PLATFORM_WARNED("You received a platform warning", true,
			(actor, subject) -> "You received a platform warning: " + subject),
	PLATFORM_BANNED("Your account was banned", true, (actor, subject) -> "Your account was banned: " + subject),
	COMMUNITY_FROZEN("Your community was frozen: c/", true,
			(actor, subject) -> "Your community was frozen: c/" + subject);

	private final String phrase;
	private final boolean important;
	private final BiFunction<String, String, String> template;

	NotificationKind(String phrase, boolean important, BiFunction<String, String, String> template) {
		this.phrase = phrase;
		this.important = important;
		this.template = template;
	}

	// actorName là tên người gây ra thông báo (có thể null với thông báo hệ thống); subject là phần bổ sung
	// như tên cộng đồng hoặc số lượt thích.
	public String message(String actorName, String subject) {
		return template.apply(actorName, subject);
	}

	public String getPhrase() {
		return phrase;
	}

	public boolean isImportant() {
		return important;
	}

	// Trả về null khi nội dung không khớp loại nào (ví dụ dòng cũ viết tay trước khi có tính năng này).
	public static NotificationKind detect(String content) {
		if (content == null) {
			return null;
		}
		return Arrays.stream(values()).filter(kind -> content.contains(kind.phrase)).findFirst().orElse(null);
	}
}
