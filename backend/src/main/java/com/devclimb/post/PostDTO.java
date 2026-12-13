package com.devclimb.post;

import java.time.Instant;
import java.util.List;

import com.devclimb.upload.AttachmentDTO;
import com.devclimb.reaction.ReactionSummaryDTO;
import com.devclimb.role.MemberRoleDTO;

// images là link ảnh đính kèm (giữ dạng chuỗi cho giao diện), files là các file không phải ảnh.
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
		List<String> tags) {

	public PostDTO(Integer id, Integer communityId, Integer authorId, String authorName, String authorImageUrl,
			String title, String content, Instant createdAt, Instant updatedAt, boolean isPinned) {
		this(id, communityId, new AuthorDTO(authorId, authorName, authorImageUrl), title, content, List.of(),
				List.of(), createdAt, updatedAt, isPinned, ReactionSummaryDTO.empty(), List.of());
	}

	public static PostDTO of(Post post) {
		Integer communityId = post.getCommunity() != null ? post.getCommunity().getId() : null;
		return new PostDTO(post.getId(), communityId, AuthorDTO.of(post.getAuthor()),
				post.getTitle(), post.getContent(), List.of(), List.of(), post.getCreatedAt(), post.getUpdatedAt(),
				post.isPinned(), ReactionSummaryDTO.empty(), List.of());
	}

	public PostDTO withAuthorRole(MemberRoleDTO role) {
		return new PostDTO(id, communityId, author.withRole(role), title, content, images, files, createdAt,
				updatedAt, isPinned, reaction, tags);
	}

	// Trả bản sao có summary mà không sửa DTO gốc.
	public PostDTO withReaction(ReactionSummaryDTO reaction) {
		return new PostDTO(id, communityId, author, title, content, images, files, createdAt, updatedAt, isPinned,
				reaction == null ? ReactionSummaryDTO.empty() : reaction, tags);
	}

	public PostDTO withAttachments(List<String> images, List<AttachmentDTO> files) {
		return new PostDTO(id, communityId, author, title, content, images, files, createdAt, updatedAt, isPinned,
				reaction, tags);
	}

	public PostDTO withTags(List<String> tags) {
		return new PostDTO(id, communityId, author, title, content, images, files, createdAt, updatedAt, isPinned,
				reaction, tags == null ? List.of() : List.copyOf(tags));
	}
}
