package com.devclimb.posttag;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

@Embeddable
public class PostTagLinkId implements Serializable {

	private static final long serialVersionUID = 1L;

	@Column(name = "tag_id")
	private Integer tagId;

	@Column(name = "post_id")
	private Integer postId;

	protected PostTagLinkId() {
	}

	public PostTagLinkId(Integer tagId, Integer postId) {
		this.tagId = tagId;
		this.postId = postId;
	}

	public Integer getTagId() {
		return tagId;
	}

	public Integer getPostId() {
		return postId;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof PostTagLinkId that)) {
			return false;
		}
		return Objects.equals(tagId, that.tagId)
				&& Objects.equals(postId, that.postId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(tagId, postId);
	}
}
