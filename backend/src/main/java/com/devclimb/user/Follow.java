package com.devclimb.user;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

// Thực thể ánh xạ quan hệ theo dõi giữa người dùng (bảng follow).
@Entity
@Table(name = "follow")
public class Follow {

	@EmbeddedId
	private FollowId id;

	protected Follow() {
	}

	public Follow(Integer followerId, Integer followeeId) {
		this.id = new FollowId(followerId, followeeId);
	}

	public FollowId getId() {
		return id;
	}
}
