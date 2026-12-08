package com.devclimb.posttag;

import com.devclimb.post.Post;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

// Bảng liên kết nhiều-nhiều giữa bài viết (post) và thẻ (tag).
@Entity
@Table(name = "post_tag")
public class PostTagLink {

	@EmbeddedId
	private PostTagLinkId id;

	@MapsId("tagId")
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "tag_id", nullable = false)
	private PostTag tag;

	@MapsId("postId")
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "post_id", nullable = false)
	private Post post;

	protected PostTagLink() {
	}

	public PostTagLink(PostTag tag, Post post) {
		this.id = new PostTagLinkId(tag.getId(), post.getId());
		this.tag = tag;
		this.post = post;
	}

	public PostTagLinkId getId() {
		return id;
	}

	public PostTag getTag() {
		return tag;
	}

	public Post getPost() {
		return post;
	}
}
