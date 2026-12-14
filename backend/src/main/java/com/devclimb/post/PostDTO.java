package com.devclimb.post;

import java.time.Instant;
import java.util.List;

import com.devclimb.upload.AttachmentDTO;
import com.devclimb.reaction.ReactionSummaryDTO;
import com.devclimb.role.MemberRoleDTO;

// images lA� link ���nh �`A-nh kA"m (gi��_ d���ng chu��-i cho giao di���n), files lA� cA�c file khA'ng ph���i ���nh.
public record PostDTO(
		Integer id,
		Integer communityId,
		AuthorDTO author,
		String title,
		String content,
		List<String> images,
		List<AttachmentDTO> files,
		Instant createdAt,
		Instant updatedAt,
		boolean isPinned,
		ReactionSummaryDTO reaction,
		List<String> tags,
		// Tổng số comment + reply của bài post gốc (chỉ dùng cho post cộng đồng top-level).
		long commentCount) {

	// Constructor dùng bởi JPQL projection hiện có trong PostRepository.
	// Giữ nguyên chữ ký cũ để không ảnh hưởng các query/feed đang hoạt động; commentCount mặc định = 0 và sẽ được gắn batch sau.
	public PostDTO(Integer id, Integer communityId, Integer authorId, String authorName, String authorImageUrl,
			String title, String content, Instant createdAt, Instant updatedAt, boolean isPinned) {
		this(id, communityId, new AuthorDTO(authorId, authorName, authorImageUrl), title, content, List.of(),
				List.of(), createdAt, updatedAt, isPinned, ReactionSummaryDTO.empty(), List.of(), 0);
	}

	public static PostDTO of(Post post) {
		Integer communityId = post.getCommunity() != null ? post.getCommunity().getId() : null;
		return new PostDTO(post.getId(), communityId, AuthorDTO.of(post.getAuthor()),
				post.getTitle(), post.getContent(), List.of(), List.of(), post.getCreatedAt(), post.getUpdatedAt(),
				post.isPinned(), ReactionSummaryDTO.empty(), List.of(), 0);
	}

	public PostDTO withAuthorRole(MemberRoleDTO role) {
		return new PostDTO(id, communityId, author.withRole(role), title, content, images, files, createdAt,
				updatedAt, isPinned, reaction, tags, commentCount);
	}

	// Tr��� b���n sao cA3 summary mA� khA'ng s��-a DTO g��`c.
	public PostDTO withReaction(ReactionSummaryDTO reaction) {
		return new PostDTO(id, communityId, author, title, content, images, files, createdAt, updatedAt, isPinned,
				reaction == null ? ReactionSummaryDTO.empty() : reaction, tags, commentCount);
	}

	public PostDTO withAttachments(List<String> images, List<AttachmentDTO> files) {
		return new PostDTO(id, communityId, author, title, content, images, files, createdAt, updatedAt, isPinned,
				reaction, tags, commentCount);
	}

	public PostDTO withTags(List<String> tags) {
		return new PostDTO(id, communityId, author, title, content, images, files, createdAt, updatedAt, isPinned,
				reaction, tags == null ? List.of() : List.copyOf(tags), commentCount);
	}

	// Gắn tổng số comment/reply cho post gốc. Dùng khi load feed/detail để frontend hiển thị đúng số comment.
	public PostDTO withCommentCount(long commentCount) {
		return new PostDTO(id, communityId, author, title, content, images, files, createdAt, updatedAt, isPinned,
				reaction, tags, Math.max(0, commentCount));
	}
}
