package com.devclimb.community;

import java.time.Instant;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "user_community")
public class UserCommunity {

	@EmbeddedId
	private UserCommunityId id;

	@Column(name = "ucom_isowner", nullable = false)
	private boolean owner;

	@Generated(event = EventType.INSERT)
	@Column(name = "ucom_joinedat", insertable = false, updatable = false)
	private Instant joinedAt;

	// Dòng được giữ lại khi rời, bị kick hoặc bị ban; thành viên thật sự chỉ khi member = true.
	@Column(name = "ucom_ismember", nullable = false)
	private boolean member;

	@Column(name = "ucom_isbanned", nullable = false)
	private boolean banned;

	protected UserCommunity() {
	}

	public UserCommunity(Integer userId, Integer communityId, boolean owner) {
		this.id = new UserCommunityId(userId, communityId);
		this.owner = owner;
		this.member = true;
	}

	public UserCommunityId getId() {
		return id;
	}

	public boolean isOwner() {
		return owner;
	}

	public Instant getJoinedAt() {
		return joinedAt;
	}

	public boolean isMember() {
		return member;
	}

	public boolean isBanned() {
		return banned;
	}

	public void leave() {
		this.member = false;
	}

	public void rejoin() {
		this.member = true;
	}

	// Bị ban thì đồng thời không còn là thành viên, khớp ràng buộc ck_ucom_banned_not_member.
	public void ban() {
		this.banned = true;
		this.member = false;
	}

	// Gỡ ban không tự đưa người đó trở lại cộng đồng; họ phải tham gia lại.
	public void unban() {
		this.banned = false;
	}
}
