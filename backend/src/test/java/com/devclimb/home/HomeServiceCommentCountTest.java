package com.devclimb.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.community.CommunityRepository;
import com.devclimb.contest.ContestRepository;
import com.devclimb.home.RecommendationModels.PostCandidate;
import com.devclimb.post.PostDTO;
import com.devclimb.post.PostRepository;
import com.devclimb.posttag.PostTagLinkRepository;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.puzzle.PuzzleService;
import com.devclimb.reaction.ReactionService;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.user.UserRepository;

// Kiểm tra HomeService gắn đúng commentCount lấy từ PostgreSQL khi dựng Home feed.
@ExtendWith(MockitoExtension.class)
class HomeServiceCommentCountTest {

	private static final int VIEWER_ID = 5;
	private static final int POST_WITH_COMMENT = 287;
	private static final int POST_WITHOUT_COMMENT = 288;

	@Mock
	private Neo4jRecommendationRepository neo4jRepository;
	@Mock
	private RecommendationScorer scorer;
	@Mock
	private WeightedSampler sampler;
	@Mock
	private UserRepository userRepository;
	@Mock
	private PostRepository postRepository;
	@Mock
	private PostTagLinkRepository postTagLinkRepository;
	@Mock
	private ReactionService reactionService;
	@Mock
	private AttachmentRepository attachmentRepository;
	@Mock
	private PuzzleRepository puzzleRepository;
	@Mock
	private PuzzleService puzzleService;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private ContestRepository contestRepository;
	@Mock
	private ScoringCacheService scoringCacheService;

	@InjectMocks
	private HomeService homeService;

	@Test
	void hydratePostsAttachesBatchCommentCountsAndDefaultsMissingPostsToZero() {
		when(postRepository.findFeedPostsByIds(anyList()))
				.thenReturn(List.of(post(POST_WITH_COMMENT), post(POST_WITHOUT_COMMENT)));
		when(reactionService.summariesFor(anyList(), anyInt())).thenReturn(Map.of());
		when(attachmentRepository.findByPostIdInOrderByIdAsc(anyList())).thenReturn(List.of());
		when(postTagLinkRepository.findTagNamesByPostIds(anyList())).thenReturn(List.of());
		when(postRepository.countCommentsByRootPostIds(anyList()))
				.thenReturn(List.<Object[]>of(new Object[] { POST_WITH_COMMENT, 1L }));

		List<HomePostItemDTO> result = hydratePosts();

		assertThat(result).hasSize(2);
		assertThat(result.get(0).post().commentCount()).isEqualTo(1L);
		assertThat(result.get(1).post().commentCount()).isZero();
		// Chỉ đếm một lần cho toàn bộ bài trong feed, không gọi riêng từng bài.
		verify(postRepository).countCommentsByRootPostIds(argThat(ids ->
				ids.size() == 2 && ids.containsAll(List.of(POST_WITH_COMMENT, POST_WITHOUT_COMMENT))));
	}

	@SuppressWarnings("unchecked")
	private List<HomePostItemDTO> hydratePosts() {
		List<PostCandidate> ranked = List.of(
				new PostCandidate(POST_WITH_COMMENT, 0L, VIEWER_ID, null, List.of(), 0L, 0L, false, false),
				new PostCandidate(POST_WITHOUT_COMMENT, 0L, VIEWER_ID, null, List.of(), 0L, 0L, false, false));
		return ReflectionTestUtils.invokeMethod(homeService, "hydratePosts", ranked, VIEWER_ID);
	}

	private static PostDTO post(int id) {
		Instant createdAt = Instant.parse("2026-01-01T00:00:00Z");
		return new PostDTO(id, null, VIEWER_ID, "Alice", null, "Title", "Body",
				createdAt, createdAt, false);
	}
}
