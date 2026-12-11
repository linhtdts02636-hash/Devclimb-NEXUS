package com.devclimb.notification;

import java.time.Instant;

import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "notification")
public class Notification {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "noti_id")
	private Integer id;

	@Column(name = "noti_userid", nullable = false)
	private Integer recipientId;

	@Column(name = "noti_actorid")
	private Integer actorId;

	@Column(name = "noti_content", nullable = false, columnDefinition = "text")
	private String content;

	@Column(name = "noti_isread", nullable = false)
	private boolean read;

	@Column(name = "noti_important", nullable = false)
	private boolean important;

	@Column(name = "noti_postid")
	private Integer postId;

	@Column(name = "noti_commid")
	private Integer communityId;

	@Column(name = "noti_puzzid")
	private Integer puzzleId;

	@Column(name = "noti_contid")
	private Integer contestId;

	@Generated(event = EventType.INSERT)
	@Column(name = "noti_createdat", insertable = false, updatable = false)
	private Instant createdAt;

	protected Notification() {
	}

	public Notification(Integer recipientId, Integer actorId, String content, boolean important, Integer postId,
			Integer communityId, Integer puzzleId, Integer contestId) {
		this.recipientId = recipientId;
		this.actorId = actorId;
		this.content = content;
		this.important = important;
		this.postId = postId;
		this.communityId = communityId;
		this.puzzleId = puzzleId;
		this.contestId = contestId;
	}

	public Integer getId() {
		return id;
	}

	public Integer getRecipientId() {
		return recipientId;
	}

	public Integer getActorId() {
		return actorId;
	}

	public String getContent() {
		return content;
	}

	public boolean isRead() {
		return read;
	}

	public boolean isImportant() {
		return important;
	}

	public Integer getPostId() {
		return postId;
	}

	public Integer getCommunityId() {
		return communityId;
	}

	public Integer getPuzzleId() {
		return puzzleId;
	}

	public Integer getContestId() {
		return contestId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
