package com.devclimb.user;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

// Khóa phức hợp gồm foll_followerid và foll_followeeid cho bảng follow.
@Embeddable
public class FollowId implements Serializable {

	private static final long serialVersionUID = 1L;

	@Column(name = "foll_followerid")
	private Integer followerId;

	@Column(name = "foll_followeeid")
	private Integer followeeId;

	protected FollowId() {
	}

	public FollowId(Integer followerId, Integer followeeId) {
		this.followerId = followerId;
		this.followeeId = followeeId;
	}

	public Integer getFollowerId() {
		return followerId;
	}

	public Integer getFolloweeId() {
		return followeeId;
	}

	@Override
	public boolean equals(Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof FollowId that)) {
			return false;
		}
		return Objects.equals(followerId, that.followerId)
				&& Objects.equals(followeeId, that.followeeId);
	}

	@Override
	public int hashCode() {
		return Objects.hash(followerId, followeeId);
	}
}
