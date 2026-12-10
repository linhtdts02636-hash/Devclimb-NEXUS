package com.devclimb.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.devclimb.home.RecommendationModels.CommunityCandidate;
import com.devclimb.home.RecommendationModels.PostCandidate;
import com.devclimb.home.RecommendationModels.PuzzleCandidate;
import com.devclimb.home.RecommendationModels.ScoredCandidate;
import com.devclimb.home.RecommendationModels.ScoringMaxes;
import com.devclimb.home.RecommendationModels.UserCandidate;
import com.devclimb.home.RecommendationModels.ViewerProfile;
import com.devclimb.home.RecommendationTraceDTO.FeatureScoreDTO;

// Kiểm thử đơn vị bộ tính điểm có trọng số RecommendationScorer (LI-U-01).
@Tag("unit")
class RecommendationScorerTest {

	private static final long NOW_MS = 1_700_000_000_000L;
	private static final long DAY_MS = 86_400_000L;

	private final RecommendationScorer scorer = new RecommendationScorer();

	@Test
	void scorePost_computesNormalizedFeaturesAndBoostsMatchedPost() {
		ViewerProfile viewer = new ViewerProfile(
				1,
				Set.of("java", "spring"),
				Set.of("dp"),
				Set.of("java", "spring", "dp"),
				2.0,
				Set.of(10),
				Set.of(20));
		ScoringMaxes maxes = new ScoringMaxes(100L, 50L, 100L, 100L, 100L, 100L);

		PostCandidate matched = new PostCandidate(
				101,
				NOW_MS,
				20,
				10,
				List.of("java", "spring", "extra"),
				100L,
				50L,
				true,
				true);
		PostCandidate cold = new PostCandidate(
				102,
				NOW_MS - 30 * DAY_MS,
				99,
				99,
				List.of("rust"),
				0L,
				0L,
				false,
				false);

		ScoredCandidate<PostCandidate> matchedScore = scorer.scorePost(matched, viewer, maxes, NOW_MS);
		ScoredCandidate<PostCandidate> coldScore = scorer.scorePost(cold, viewer, maxes, NOW_MS);

		// Khi tất cả 6 đặc trưng đạt tối đa (1.0), tổng điểm chuẩn hóa phải bằng đúng 1.0.
		assertThat(matchedScore.id()).isEqualTo(101);
		assertThat(matchedScore.score()).isCloseTo(1.0, within(1e-9));
		assertThat(matchedScore.features()).hasSize(6);
		assertThat(matchedScore.features()).extracting(FeatureScoreDTO::key)
				.containsExactly("likes", "following", "community", "topic", "comments", "freshness");
		assertThat(coldScore.score()).isLessThan(0.01);
	}

	@Test
	void scorePost_handlesMissingTimestampAndEmptyViewerTags() {
		ViewerProfile emptyViewer = new ViewerProfile(2, Set.of(), Set.of(), Set.of(), 0.0, Set.of(), Set.of());
		ScoringMaxes maxes = new ScoringMaxes(0L, 0L, 0L, 0L, 0L, 0L);
		PostCandidate noTimestamp = new PostCandidate(103, 0L, null, null, List.of(), 5L, 2L, false, false);

		ScoredCandidate<PostCandidate> scored = scorer.scorePost(noTimestamp, emptyViewer, maxes, NOW_MS);

		assertThat(scored.score()).isEqualTo(0.0);
		FeatureScoreDTO freshness = scored.features().stream()
				.filter(f -> f.key().equals("freshness"))
				.findFirst()
				.orElseThrow();
		assertThat(freshness.rawDisplay()).isEqualTo("n/a");
		assertThat(freshness.formula()).contains("no timestamp");
	}

	@Test
	void scorePuzzle_appliesDifficultyFitAndTagOverlap() {
		ViewerProfile viewer = new ViewerProfile(
				1,
				Set.of(),
				Set.of("dp", "graphs"),
				Set.of("dp", "graphs"),
				2.0,
				Set.of(10),
				Set.of(20));
		ScoringMaxes maxes = new ScoringMaxes(10L, 10L, 50L, 10L, 10L, 10L);

		// Độ khó mục tiêu = min(3.0, 2.0 + 1.0) = 3.0 -> puzzle độ khó 3 đạt điểm tối đa 1.0 ở difficultyFit.
		PuzzleCandidate ideal = new PuzzleCandidate(201, 3, NOW_MS, 10, List.of("dp", "graphs"), 50L, 25L, true, true, false);
		PuzzleCandidate mismatched = new PuzzleCandidate(202, 1, NOW_MS - 20 * DAY_MS, 99, List.of("math"), 0L, 0L, false, false, false);

		ScoredCandidate<PuzzleCandidate> idealScored = scorer.scorePuzzle(ideal, viewer, maxes, 10L, 10L, NOW_MS);
		ScoredCandidate<PuzzleCandidate> mismatchedScored = scorer.scorePuzzle(mismatched, viewer, maxes, 0L, 10L, NOW_MS);

		assertThat(idealScored.score()).isCloseTo(1.0, within(1e-9));
		assertThat(mismatchedScored.score()).isLessThan(0.1);
	}

	@Test
	void scoreUser_scoresMutualFollowsLikedPostsAndSharedCommunity() {
		ViewerProfile viewer = new ViewerProfile(1, Set.of(), Set.of(), Set.of(), 0.0, Set.of(1), Set.of(2, 3));
		ScoringMaxes maxes = new ScoringMaxes(10L, 10L, 10L, 20L, 40L, 10L);

		UserCandidate strong = new UserCandidate(301, 20L, 2L, 5L, 40, 2L, 3, true);
		UserCandidate weak = new UserCandidate(302, 0L, 0L, 0L, 0, 0L, 0, false);

		ScoredCandidate<UserCandidate> strongScored = scorer.scoreUser(strong, viewer, maxes, 5L);
		ScoredCandidate<UserCandidate> weakScored = scorer.scoreUser(weak, viewer, maxes, 5L);

		assertThat(strongScored.score()).isCloseTo(1.0, within(1e-9));
		assertThat(weakScored.score()).isEqualTo(0.0);
	}

	@Test
	void scoreCommunity_capsFollowedMembersAtTenAndResolvesWeightTotals() {
		ViewerProfile viewer = new ViewerProfile(1, Set.of("java"), Set.of("graphs"), Set.of("java", "graphs"), 1.0, Set.of(), Set.of());
		ScoringMaxes maxes = new ScoringMaxes(10L, 10L, 10L, 10L, 10L, 100L);

		CommunityCandidate topCommunity = new CommunityCandidate(401, List.of("java", "graphs"), 8L, 100L, 15L);
		ScoredCandidate<CommunityCandidate> scored = scorer.scoreCommunity(topCommunity, viewer, maxes, 8L);

		assertThat(scored.score()).isCloseTo(1.0, within(1e-9));
		assertThat(RecommendationScorer.weightTotalFor("post")).isEqualTo(150.0);
		assertThat(RecommendationScorer.weightTotalFor("puzzle")).isEqualTo(185.0);
		assertThat(RecommendationScorer.weightTotalFor("user")).isEqualTo(180.0);
		assertThat(RecommendationScorer.weightTotalFor("community")).isEqualTo(140.0);
		assertThat(RecommendationScorer.weightTotalFor("unknown")).isEqualTo(1.0);
	}
}
