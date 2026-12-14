package com.devclimb.comment;

import java.time.Instant;

import com.devclimb.post.AuthorDTO;
import com.devclimb.reaction.ReactionSummaryDTO;
import com.devclimb.role.MemberRoleDTO;

// DTO trả về cho một comment/reply của post cộng đồng.
// - postId: id bài post gốc (root post)
// - parentId: id comment cha (null nếu là comment cấp 1)
// - directReplyCount: số reply con trực tiếp (phục vụ nút Show more / ẩn hiện nhánh)
// - replyTo: thông tin tác giả đang được reply (phục vụ UI "Replying to @...")
public record CommentDTO(
		Integer id,
		Integer postId,
		Integer parentId,
		AuthorDTO author,
		String content,
		Instant createdAt,
		Instant updatedAt,
		ReactionSummaryDTO reaction,
		int directReplyCount,
		ReplyToDTO replyTo) {

	// Constructor tiện dụng cho query/projection đơn giản; các field bổ sung sẽ được gắn sau.
	public CommentDTO(Integer id, Integer postId, Integer parentId, AuthorDTO author, String content,
			Instant createdAt, Instant updatedAt) {
		this(id, postId, parentId, author, content, createdAt, updatedAt, ReactionSummaryDTO.empty(), 0, null);
	}

	public CommentDTO withAuthorRole(MemberRoleDTO role) {
		return new CommentDTO(id, postId, parentId, author.withRole(role), content, createdAt, updatedAt, reaction,
				directReplyCount, replyTo);
	}

	public CommentDTO withReaction(ReactionSummaryDTO reaction) {
		return new CommentDTO(id, postId, parentId, author, content, createdAt, updatedAt,
				reaction == null ? ReactionSummaryDTO.empty() : reaction, directReplyCount, replyTo);
	}

	public CommentDTO withDirectReplyCount(int directReplyCount) {
		return new CommentDTO(id, postId, parentId, author, content, createdAt, updatedAt, reaction,
				Math.max(0, directReplyCount), replyTo);
	}

	public CommentDTO withReplyTo(ReplyToDTO replyTo) {
		return new CommentDTO(id, postId, parentId, author, content, createdAt, updatedAt, reaction,
				directReplyCount, replyTo);
	}

	// Thông tin tối thiểu của comment cha để frontend hiển thị "Replying to @name".
	public record ReplyToDTO(Integer userId, String name) {
	}
}
