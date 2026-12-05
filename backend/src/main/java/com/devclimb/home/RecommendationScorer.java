package com.devclimb.home;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

import com.devclimb.home.RecommendationModels.CommunityCandidate;
import com.devclimb.home.RecommendationModels.PostCandidate;
import com.devclimb.home.RecommendationModels.PuzzleCandidate;
import com.devclimb.home.RecommendationModels.ScoredCandidate;
import com.devclimb.home.RecommendationModels.ScoringMaxes;
import com.devclimb.home.RecommendationModels.UserCandidate;
import com.devclimb.home.RecommendationModels.ViewerProfile;
import com.devclimb.home.RecommendationTraceDTO.FeatureScoreDTO;

// Bộ tính điểm có trọng số chuẩn hóa (tổng = 1.00) cho 4 loại ứng viên theo mục 2.5.4–2.5.6.
@Component
public class RecommendationScorer {

	private static final double DAY_MS = 86_400_000.0;
	// Bài viết giảm điểm nhanh hơn puzzle vì tính thời sự ngắn hơn (mục 2.5.4b).
	private static final double POST_DECAY_LAMBDA = 0.2;
	private static final double PUZZLE_DECAY_LAMBDA = 0.025;

	// Tổng trọng số thô từng loại để chuẩn hóa tổng trọng số về đúng 1.00 (mục 2.5.5–2.5.6).
	private static final double POST_WEIGHT_TOTAL = 150.0;
	private static final double USER_WEIGHT_TOTAL = 180.0;
	private static final double PUZZLE_WEIGHT_TOTAL = 185.0;
	private static final double COMMUNITY_WEIGHT_TOTAL = 140.0;
	// Ngưỡng trần cố định cho số thành viên đang follow trong cộng đồng được gợi ý.
	private static final double MAX_FOLLOWED_MEMBERS_IN_COMMUNITY = 10.0;

	public ScoredCandidate<PostCandidate> scorePost(
			PostCandidate item,
			ViewerProfile viewer,
			ScoringMaxes maxes,
			long nowMs) {
		double likes = logNorm(item.likeCount(), maxes.maxPostLikes());
		double authorFollowed = item.authorFollowed() ? 1.0 : 0.0;
		double inCommunity = item.inViewerCommunity() ? 1.0 : 0.0;
		double sharedTags = overlapRatio(viewer.likedPostTags(), item.tagNames());
		double comments = logNorm(item.commentCount(), maxes.maxPostComments());
		double freshness = timeDecay(item.createdAtMs(), nowMs, POST_DECAY_LAMBDA);

		List<FeatureScoreDTO> features = List.of(
				feature("likes", "Likes", 35.0 / POST_WEIGHT_TOTAL, item.likeCount(), likes),
				feature("following", "Author followed", 35.0 / POST_WEIGHT_TOTAL, authorFollowed, authorFollowed),
				feature("community", "Community", 25.0 / POST_WEIGHT_TOTAL, inCommunity, inCommunity),
				feature("topic", "Shared liked tags", 20.0 / POST_WEIGHT_TOTAL, sharedTags, sharedTags),
				feature("comments", "Comments", 20.0 / POST_WEIGHT_TOTAL, item.commentCount(), comments),
				feature("freshness", "Freshness", 15.0 / POST_WEIGHT_TOTAL, item.createdAtMs(), freshness));
		return new ScoredCandidate<>(item.id(), item, sumWeighted(features), features);
	}

	public ScoredCandidate<PuzzleCandidate> scorePuzzle(
			PuzzleCandidate item,
			ViewerProfile viewer,
			ScoringMaxes maxes,
			long puzzleComments,
			long maxPuzzleComments,
			long nowMs) {
		double submitPopularity = logNorm(item.totalSubmits(), maxes.maxPuzzleSubmits());
		double targetDifficulty = Math.min(3.0, viewer.avgSolvedDifficulty() + 1.0);
		double difficulty = difficultyFit(targetDifficulty, item.difficulty());
		double tags = overlapRatio(viewer.solvedPuzzleTags(), item.tagNames());
		double authorFollowed = item.authorFollowed() ? 1.0 : 0.0;
		double inCommunity = item.inViewerCommunity() ? 1.0 : 0.0;
		double freshness = timeDecay(item.createdAtMs(), nowMs, PUZZLE_DECAY_LAMBDA);
		double comments = logNorm(puzzleComments, maxPuzzleComments);

		List<FeatureScoreDTO> features = List.of(
				feature("submissions", "Submissions", 30.0 / PUZZLE_WEIGHT_TOTAL, item.totalSubmits(), submitPopularity),
				feature("difficulty", "Difficulty fit", 35.0 / PUZZLE_WEIGHT_TOTAL, item.difficulty(), difficulty),
				feature("topic", "Tags", 45.0 / PUZZLE_WEIGHT_TOTAL, tags, tags),
				feature("author", "Author followed", 25.0 / PUZZLE_WEIGHT_TOTAL, authorFollowed, authorFollowed),
				feature("community", "Community", 25.0 / PUZZLE_WEIGHT_TOTAL, inCommunity, inCommunity),
				feature("freshness", "Freshness", 10.0 / PUZZLE_WEIGHT_TOTAL, item.createdAtMs(), freshness),
				feature("comments", "Comments", 15.0 / PUZZLE_WEIGHT_TOTAL, puzzleComments, comments));
		return new ScoredCandidate<>(item.id(), item, sumWeighted(features), features);
	}

	public ScoredCandidate<UserCandidate> scoreUser(
			UserCandidate item,
			ViewerProfile viewer,
			ScoringMaxes maxes,
			long maxLikedPostsByViewer) {
		double followers = logNorm(item.followerCount(), maxes.maxUserFollowers());
		double mutualFollows = logNorm(item.mutualFollowCount(), Math.max(1L, viewer.followedUserIds().size()));
		double likedPosts = logNorm(item.likedPostCountByViewer(), maxLikedPostsByViewer);
		double solved = logNorm(item.solvedCount(), maxes.maxUserSolved());
		double sameCommunity = item.sharedCommunityCount() > 0L ? 1.0 : 0.0;

		List<FeatureScoreDTO> features = List.of(
				feature("followers", "Followers", 40.0 / USER_WEIGHT_TOTAL, item.followerCount(), followers),
				feature("mutualFollows", "Mutual follows", 50.0 / USER_WEIGHT_TOTAL, item.mutualFollowCount(), mutualFollows),
				feature("likedPosts", "Liked posts", 35.0 / USER_WEIGHT_TOTAL, item.likedPostCountByViewer(), likedPosts),
				feature("solved", "Solved puzzles", 25.0 / USER_WEIGHT_TOTAL, item.solvedCount(), solved),
				feature("community", "Same community", 30.0 / USER_WEIGHT_TOTAL, sameCommunity, sameCommunity));
		return new ScoredCandidate<>(item.id(), item, sumWeighted(features), features);
	}

	public ScoredCandidate<CommunityCandidate> scoreCommunity(
			CommunityCandidate item,
			ViewerProfile viewer,
			ScoringMaxes maxes,
			long maxLikedInPool) {
		double tags = overlapRatio(viewer.allPreferredTags(), item.tagNames());
		double likedPosts = logNorm(item.likedPostsInCommunity(), maxLikedInPool);
		double members = logNorm(item.memberCount(), maxes.maxCommunityMembers());
		double followedMembers = logNorm(
				item.followedMembersInCommunity(),
				MAX_FOLLOWED_MEMBERS_IN_COMMUNITY);

		List<FeatureScoreDTO> features = List.of(
				feature("topic", "Community tags", 40.0 / COMMUNITY_WEIGHT_TOTAL, tags, tags),
				feature("likedPosts", "Liked posts", 35.0 / COMMUNITY_WEIGHT_TOTAL, item.likedPostsInCommunity(), likedPosts),
				feature("members", "Member count", 30.0 / COMMUNITY_WEIGHT_TOTAL, item.memberCount(), members),
				feature("followedAuthors", "Followed members", 35.0 / COMMUNITY_WEIGHT_TOTAL, item.followedMembersInCommunity(), followedMembers));
		return new ScoredCandidate<>(item.id(), item, sumWeighted(features), features);
	}

	private static FeatureScoreDTO feature(String key, String label, double weight, double raw, double normalized) {
		double clamped = clamp01(normalized);
		return new FeatureScoreDTO(key, label, weight, raw, clamped, clamped * weight);
	}

	private static double sumWeighted(List<FeatureScoreDTO> features) {
		double total = 0.0;
		for (FeatureScoreDTO f : features) {
			total += f.weighted();
		}
		return total;
	}

	static double clamp01(double value) {
		if (!Double.isFinite(value)) {
			return 0.0;
		}
		return Math.max(0.0, Math.min(1.0, value));
	}

	// Chuẩn hóa logarit giúp giảm chênh lệch quá lớn từ các nội dung có tương tác đột biến (mục 2.5.4a).
	static double logNorm(double value, double maxValue) {
		if (value <= 0.0 || maxValue <= 0.0) {
			return 0.0;
		}
		return clamp01(Math.log1p(value) / Math.log1p(maxValue));
	}

	static double timeDecay(long createdAtMs, long nowMs, double decayLambda) {
		if (createdAtMs <= 0L) {
			return 0.0;
		}
		double ageDays = Math.max(0.0, (nowMs - createdAtMs) / DAY_MS);
		return clamp01(Math.exp(-decayLambda * ageDays));
	}

	// Công thức mục 2.5.4c: f(d) = max(0, 1 - 0.5 * |d_target - d_puzzle|).
	static double difficultyFit(double targetDifficulty, double candidateDifficulty) {
		return clamp01(1.0 - 0.5 * Math.abs(targetDifficulty - candidateDifficulty));
	}

	// Tỉ lệ trùng khớp tập nguồn trên tập ứng viên: không phạt ứng viên có thêm nhiều tag phụ.
	static double overlapRatio(Collection<String> source, Collection<String> candidate) {
		if (source == null || source.isEmpty() || candidate == null || candidate.isEmpty()) {
			return 0.0;
		}
		Set<String> candidateSet = new HashSet<>(candidate);
		long shared = source.stream().filter(candidateSet::contains).count();
		return clamp01((double) shared / source.size());
	}
}
