package com.devclimb.home;

import java.time.Instant;

import com.devclimb.home.RecommendationModels.ScoringMaxes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

// Lưu snapshot các ngưỡng tối đa toàn cục trong bảng cache để tái sử dụng trong 1 giờ.
@Entity
@Table(name = "cache")
public class ScoringCache {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "cach_id")
	private Integer id;

	@Column(name = "cach_postlikesmax", nullable = false)
	private long postLikesMax;

	@Column(name = "cach_postcommentsmax", nullable = false)
	private long postCommentsMax;

	@Column(name = "cach_puzzlesubmitsmax", nullable = false)
	private long puzzleSubmitsMax;

	@Column(name = "cach_userfollowersmax", nullable = false)
	private long userFollowersMax;

	@Column(name = "cach_usersolvedmax", nullable = false)
	private long userSolvedMax;

	@Column(name = "cach_communitymembersmax", nullable = false)
	private long communityMembersMax;

	@Column(name = "cach_puzzlecommentsmax", nullable = false)
	private long puzzleCommentsMax;

	@Column(name = "cach_createdat", nullable = false)
	private Instant createdAt;

	protected ScoringCache() {
	}

	public ScoringCache(ScoringMaxes maxes, long puzzleCommentsMax, Instant createdAt) {
		this.postLikesMax = maxes.maxPostLikes();
		this.postCommentsMax = maxes.maxPostComments();
		this.puzzleSubmitsMax = maxes.maxPuzzleSubmits();
		this.userFollowersMax = maxes.maxUserFollowers();
		this.userSolvedMax = maxes.maxUserSolved();
		this.communityMembersMax = maxes.maxCommunityMembers();
		this.puzzleCommentsMax = Math.max(1L, puzzleCommentsMax);
		this.createdAt = createdAt;
	}

	public Integer getId() {
		return id;
	}

	public long getPuzzleCommentsMax() {
		return puzzleCommentsMax;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public ScoringMaxes toScoringMaxes() {
		return new ScoringMaxes(
				Math.max(1L, postLikesMax),
				Math.max(1L, postCommentsMax),
				Math.max(1L, puzzleSubmitsMax),
				Math.max(1L, userFollowersMax),
				Math.max(1L, userSolvedMax),
				Math.max(1L, communityMembersMax));
	}
}
