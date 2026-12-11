package com.devclimb.home;

import java.util.List;
import java.util.Set;

// Các cấu trúc dữ liệu nội bộ dùng giữa bước truy xuất Neo4j và bộ tính điểm xếp hạng.
public final class RecommendationModels {

	private RecommendationModels() {
	}

	public record ScoringMaxes(
			long maxPostLikes,
			long maxPostComments,
			long maxPuzzleSubmits,
			long maxUserFollowers,
			long maxUserSolved,
			long maxCommunityMembers) {
	}

	public record ViewerProfile(
			int userId,
			Set<String> likedPostTags,
			Set<String> solvedPuzzleTags,
			Set<String> allPreferredTags,
			double avgSolvedDifficulty,
			Set<Integer> joinedCommunityIds,
			Set<Integer> followedUserIds) {
	}

	public record PostCandidate(
			int id,
			long createdAtMs,
			Integer authorId,
			Integer communityId,
			List<String> tagNames,
			long likeCount,
			long commentCount,
			boolean authorFollowed,
			boolean inViewerCommunity) {
	}

	public record PuzzleCandidate(
			int id,
			int difficulty,
			long createdAtMs,
			Integer communityId,
			List<String> tagNames,
			long totalSubmits,
			long solvedSubmits,
			boolean authorFollowed,
			boolean inViewerCommunity,
			boolean solvedByViewer) {
	}

	public record UserCandidate(
			int id,
			long followerCount,
			long mutualFollowCount,
			long likedPostCountByViewer,
			int solvedCount,
			long sharedCommunityCount,
			int communityCount,
			boolean followsViewer) {
	}

	public record CommunityCandidate(
			int id,
			List<String> tagNames,
			long likedPostsInCommunity,
			long memberCount,
			long followedMembersInCommunity) {
	}

	public record ScoredCandidate<T>(
			int id,
			T candidate,
			double score,
			List<RecommendationTraceDTO.FeatureScoreDTO> features) {
	}
}
