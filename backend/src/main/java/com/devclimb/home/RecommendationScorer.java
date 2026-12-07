package com.devclimb.home;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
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
		OverlapResult sharedTags = overlapDetails(viewer.likedPostTags(), item.tagNames());
		double comments = logNorm(item.commentCount(), maxes.maxPostComments());
		double ageDays = computeAgeDays(item.createdAtMs(), nowMs);
		double freshness = timeDecay(item.createdAtMs(), nowMs, POST_DECAY_LAMBDA);

		List<FeatureScoreDTO> features = List.of(
				logFeature("likes", "Likes", 35.0, POST_WEIGHT_TOTAL, item.likeCount(), maxes.maxPostLikes(), likes),
				binaryFeature("following", "Author followed", 35.0, POST_WEIGHT_TOTAL, item.authorFollowed(), authorFollowed),
				binaryFeature("community", "Community", 25.0, POST_WEIGHT_TOTAL, item.inViewerCommunity(), inCommunity),
				overlapFeature("topic", "Shared liked tags", 20.0, POST_WEIGHT_TOTAL, sharedTags),
				logFeature("comments", "Comments", 20.0, POST_WEIGHT_TOTAL, item.commentCount(), maxes.maxPostComments(), comments),
				decayFeature("freshness", "Freshness", 15.0, POST_WEIGHT_TOTAL, item.createdAtMs(), ageDays, POST_DECAY_LAMBDA, freshness));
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
		OverlapResult tags = overlapDetails(viewer.solvedPuzzleTags(), item.tagNames());
		double authorFollowed = item.authorFollowed() ? 1.0 : 0.0;
		double inCommunity = item.inViewerCommunity() ? 1.0 : 0.0;
		double ageDays = computeAgeDays(item.createdAtMs(), nowMs);
		double freshness = timeDecay(item.createdAtMs(), nowMs, PUZZLE_DECAY_LAMBDA);
		double comments = logNorm(puzzleComments, maxPuzzleComments);

		List<FeatureScoreDTO> features = List.of(
				logFeature("submissions", "Submissions", 30.0, PUZZLE_WEIGHT_TOTAL, item.totalSubmits(), maxes.maxPuzzleSubmits(), submitPopularity),
				difficultyFeature("difficulty", "Difficulty fit", 35.0, PUZZLE_WEIGHT_TOTAL, targetDifficulty, item.difficulty(), difficulty),
				overlapFeature("topic", "Tags", 45.0, PUZZLE_WEIGHT_TOTAL, tags),
				binaryFeature("author", "Author followed", 25.0, PUZZLE_WEIGHT_TOTAL, item.authorFollowed(), authorFollowed),
				binaryFeature("community", "Community", 25.0, PUZZLE_WEIGHT_TOTAL, item.inViewerCommunity(), inCommunity),
				decayFeature("freshness", "Freshness", 10.0, PUZZLE_WEIGHT_TOTAL, item.createdAtMs(), ageDays, PUZZLE_DECAY_LAMBDA, freshness),
				logFeature("comments", "Comments", 15.0, PUZZLE_WEIGHT_TOTAL, puzzleComments, maxPuzzleComments, comments));
		return new ScoredCandidate<>(item.id(), item, sumWeighted(features), features);
	}

	public ScoredCandidate<UserCandidate> scoreUser(
			UserCandidate item,
			ViewerProfile viewer,
			ScoringMaxes maxes,
			long maxLikedPostsByViewer) {
		long maxFollowing = Math.max(1L, viewer.followedUserIds().size());
		double followers = logNorm(item.followerCount(), maxes.maxUserFollowers());
		double mutualFollows = logNorm(item.mutualFollowCount(), maxFollowing);
		double likedPosts = logNorm(item.likedPostCountByViewer(), maxLikedPostsByViewer);
		double solved = logNorm(item.solvedCount(), maxes.maxUserSolved());
		boolean sharesComm = item.sharedCommunityCount() > 0L;
		double sameCommunity = sharesComm ? 1.0 : 0.0;

		List<FeatureScoreDTO> features = List.of(
				logFeature("followers", "Followers", 40.0, USER_WEIGHT_TOTAL, item.followerCount(), maxes.maxUserFollowers(), followers),
				logFeature("mutualFollows", "Mutual follows", 50.0, USER_WEIGHT_TOTAL, item.mutualFollowCount(), maxFollowing, mutualFollows),
				logFeature("likedPosts", "Liked posts", 35.0, USER_WEIGHT_TOTAL, item.likedPostCountByViewer(), maxLikedPostsByViewer, likedPosts),
				logFeature("solved", "Solved puzzles", 25.0, USER_WEIGHT_TOTAL, item.solvedCount(), maxes.maxUserSolved(), solved),
				binaryFeature("community", "Same community", 30.0, USER_WEIGHT_TOTAL, sharesComm, sameCommunity));
		return new ScoredCandidate<>(item.id(), item, sumWeighted(features), features);
	}

	public ScoredCandidate<CommunityCandidate> scoreCommunity(
			CommunityCandidate item,
			ViewerProfile viewer,
			ScoringMaxes maxes,
			long maxLikedInPool) {
		OverlapResult tags = overlapDetails(viewer.allPreferredTags(), item.tagNames());
		double likedPosts = logNorm(item.likedPostsInCommunity(), maxLikedInPool);
		double members = logNorm(item.memberCount(), maxes.maxCommunityMembers());
		double followedMembers = logNorm(
				item.followedMembersInCommunity(),
				MAX_FOLLOWED_MEMBERS_IN_COMMUNITY);

		List<FeatureScoreDTO> features = List.of(
				overlapFeature("topic", "Community tags", 40.0, COMMUNITY_WEIGHT_TOTAL, tags),
				logFeature("likedPosts", "Liked posts", 35.0, COMMUNITY_WEIGHT_TOTAL, item.likedPostsInCommunity(), maxLikedInPool, likedPosts),
				logFeature("members", "Member count", 30.0, COMMUNITY_WEIGHT_TOTAL, item.memberCount(), maxes.maxCommunityMembers(), members),
				logFeature("followedAuthors", "Followed members", 35.0, COMMUNITY_WEIGHT_TOTAL, item.followedMembersInCommunity(), (long) MAX_FOLLOWED_MEMBERS_IN_COMMUNITY, followedMembers));
		return new ScoredCandidate<>(item.id(), item, sumWeighted(features), features);
	}

	// Trả về tổng trọng số thô theo loại để hiển thị công thức chuẩn hóa ở Clear-glass.
	public static double weightTotalFor(String type) {
		return switch (type) {
			case "post" -> POST_WEIGHT_TOTAL;
			case "puzzle" -> PUZZLE_WEIGHT_TOTAL;
			case "user" -> USER_WEIGHT_TOTAL;
			case "community" -> COMMUNITY_WEIGHT_TOTAL;
			default -> 1.0;
		};
	}

	// Đóng gói thông số chuẩn hóa logarit (logNorm) và chuỗi công thức hiển thị cho Clear-glass.
	private static FeatureScoreDTO logFeature(
			String key,
			String label,
			double rawWeight,
			double weightTotal,
			double raw,
			long maxValue,
			double normalized) {
		String rawDisplay = String.format(Locale.US, "%d / max %d", Math.round(raw), maxValue);
		String formula = String.format(Locale.US, "log1p(%d) / log1p(%d) × (%.0f / %.0f)",
				Math.round(raw), maxValue, rawWeight, weightTotal);
		return feature(key, label, "logNorm", formula, rawDisplay, rawWeight / weightTotal, raw, normalized);
	}

	// Đóng gói thông số suy giảm theo thời gian (timeDecay) kèm số ngày tuổi dễ đọc.
	private static FeatureScoreDTO decayFeature(
			String key,
			String label,
			double rawWeight,
			double weightTotal,
			long createdAtMs,
			double ageDays,
			double lambda,
			double normalized) {
		String rawDisplay = createdAtMs <= 0L ? "n/a" : String.format(Locale.US, "%.2fd ago", ageDays);
		String formula = createdAtMs <= 0L
				? String.format(Locale.US, "0 (no timestamp) × (%.0f / %.0f)", rawWeight, weightTotal)
				: String.format(Locale.US, "exp(-%.3f × %.2fd) × (%.0f / %.0f)", lambda, ageDays, rawWeight, weightTotal);
		return feature(key, label, "timeDecay", formula, rawDisplay, rawWeight / weightTotal, ageDays, normalized);
	}

	// Đóng gói tỉ lệ trùng khớp tập tag giữa người xem và ứng viên (overlap).
	private static FeatureScoreDTO overlapFeature(
			String key,
			String label,
			double rawWeight,
			double weightTotal,
			OverlapResult overlap) {
		String rawDisplay = String.format(Locale.US, "%d / %d tags", overlap.shared(), overlap.sourceTotal());
		String formula = overlap.sourceTotal() == 0
				? String.format(Locale.US, "0 (no user tags) × (%.0f / %.0f)", rawWeight, weightTotal)
				: String.format(Locale.US, "(%d / %d) × (%.0f / %.0f)",
						overlap.shared(), overlap.sourceTotal(), rawWeight, weightTotal);
		return feature(key, label, "overlap", formula, rawDisplay, rawWeight / weightTotal, overlap.ratio(), overlap.ratio());
	}

	// Đóng gói điểm phù hợp độ khó dựa trên khoảng cách tới độ khó mục tiêu của người xem.
	private static FeatureScoreDTO difficultyFeature(
			String key,
			String label,
			double rawWeight,
			double weightTotal,
			double targetDifficulty,
			double candidateDifficulty,
			double normalized) {
		String rawDisplay = String.format(Locale.US, "diff %.0f (target %.2f)", candidateDifficulty, targetDifficulty);
		String formula = String.format(Locale.US, "max(0, 1 - 0.5×|%.2f - %.0f|) × (%.0f / %.0f)",
				targetDifficulty, candidateDifficulty, rawWeight, weightTotal);
		return feature(key, label, "difficultyFit", formula, rawDisplay, rawWeight / weightTotal, candidateDifficulty, normalized);
	}

	// Đóng gói đặc trưng nhị phân (0 hoặc 1) như đã follow tác giả hoặc cùng cộng đồng.
	private static FeatureScoreDTO binaryFeature(
			String key,
			String label,
			double rawWeight,
			double weightTotal,
			boolean matched,
			double normalized) {
		String rawDisplay = matched ? "true (1)" : "false (0)";
		String formula = String.format(Locale.US, "%s × (%.0f / %.0f)",
				matched ? "1.0" : "0.0", rawWeight, weightTotal);
		return feature(key, label, "binary", formula, rawDisplay, rawWeight / weightTotal, normalized, normalized);
	}

	// Kẹp giá trị chuẩn hóa vào [0, 1] rồi nhân trọng số để tính phần đóng góp vào tổng điểm.
	private static FeatureScoreDTO feature(
			String key,
			String label,
			String method,
			String formula,
			String rawDisplay,
			double weight,
			double raw,
			double normalized) {
		double clamped = clamp01(normalized);
		return new FeatureScoreDTO(key, label, method, formula, rawDisplay, weight, raw, clamped, clamped * weight);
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

	static double computeAgeDays(long createdAtMs, long nowMs) {
		if (createdAtMs <= 0L) {
			return 0.0;
		}
		return Math.max(0.0, (nowMs - createdAtMs) / DAY_MS);
	}

	static double timeDecay(long createdAtMs, long nowMs, double decayLambda) {
		if (createdAtMs <= 0L) {
			return 0.0;
		}
		return clamp01(Math.exp(-decayLambda * computeAgeDays(createdAtMs, nowMs)));
	}

	// Công thức mục 2.5.4c: f(d) = max(0, 1 - 0.5 * |d_target - d_puzzle|).
	static double difficultyFit(double targetDifficulty, double candidateDifficulty) {
		return clamp01(1.0 - 0.5 * Math.abs(targetDifficulty - candidateDifficulty));
	}

	// Tỉ lệ trùng khớp tập nguồn trên tập ứng viên: không phạt ứng viên có thêm nhiều tag phụ.
	static double overlapRatio(Collection<String> source, Collection<String> candidate) {
		return overlapDetails(source, candidate).ratio();
	}

	private static OverlapResult overlapDetails(Collection<String> source, Collection<String> candidate) {
		if (source == null || source.isEmpty()) {
			return new OverlapResult(0L, 0L, 0.0);
		}
		if (candidate == null || candidate.isEmpty()) {
			return new OverlapResult(0L, source.size(), 0.0);
		}
		Set<String> candidateSet = new HashSet<>(candidate);
		long shared = source.stream().filter(candidateSet::contains).count();
		double ratio = clamp01((double) shared / source.size());
		return new OverlapResult(shared, source.size(), ratio);
	}

	private record OverlapResult(long shared, long sourceTotal, double ratio) {
	}
}
