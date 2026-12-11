package com.devclimb.home;

import static com.devclimb.support.TestData.assertErrorCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityDTO;
import com.devclimb.community.CommunityRepository;
import com.devclimb.contest.Contest;
import com.devclimb.contest.ContestRepository;
import com.devclimb.home.HomeService.BatchLimits;
import com.devclimb.home.HomeSidebarResponse.TagCountDTO;
import com.devclimb.home.RecommendationModels.CommunityCandidate;
import com.devclimb.home.RecommendationModels.PostCandidate;
import com.devclimb.home.RecommendationModels.PuzzleCandidate;
import com.devclimb.home.RecommendationModels.ScoringMaxes;
import com.devclimb.home.RecommendationModels.UserCandidate;
import com.devclimb.home.RecommendationModels.ViewerProfile;
import com.devclimb.home.ScoringCacheService.MaxSnapshot;
import com.devclimb.post.PostDTO;
import com.devclimb.post.PostRepository;
import com.devclimb.posttag.PostTagLinkRepository;
import com.devclimb.puzzle.Puzzle;
import com.devclimb.puzzle.PuzzleDTO;
import com.devclimb.puzzle.PuzzleDifficulty;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.puzzle.PuzzleService;
import com.devclimb.reaction.ReactionService;
import com.devclimb.reaction.ReactionSummaryDTO;
import com.devclimb.support.TestData;
import com.devclimb.upload.Attachment;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.upload.AttachmentType;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

// Kiểm thử đơn vị điều phối đề xuất HomeService (LI-U-04).
@ExtendWith(MockitoExtension.class)
@Tag("unit")
class HomeServiceTest {

	@Mock
	private Neo4jRecommendationRepository neo4jRepository;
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

	private HomeService homeService;

	@BeforeEach
	void setUp() {
		homeService = new HomeService(
				neo4jRepository,
				new RecommendationScorer(),
				new WeightedSampler(),
				userRepository,
				postRepository,
				postTagLinkRepository,
				reactionService,
				attachmentRepository,
				puzzleRepository,
				puzzleService,
				communityRepository,
				contestRepository,
				scoringCacheService);
	}

	@Test
	void getFeed_throwsUserNotFoundWhenViewerMissing() {
		AuthenticatedFirebaseUser firebaseUser = TestData.firebaseUser();
		when(userRepository.findByFirebaseUid(firebaseUser.firebaseUid())).thenReturn(Optional.empty());

		assertErrorCode(
				() -> homeService.getFeed(firebaseUser, new HomeFeedRequest(null, null, null, null, null, 25, false)),
				ErrorCode.USER_NOT_FOUND);
	}

	@Test
	void getFeed_hydratesParallelResultsAndMarksExhaustedOnPartialFinalBatch() {
		AuthenticatedFirebaseUser firebaseUser = TestData.firebaseUser();
		User viewer = TestData.user(1);
		User suggestedUser = TestData.user(20);
		User inactiveUser = TestData.user(21);
		ReflectionTestUtils.setField(inactiveUser, "active", false);
		Community publicComm = TestData.community(10, "algo-club", true, 3);
		ReflectionTestUtils.setField(publicComm, "imageUrl", "https://cdn.example/comm.png");

		when(userRepository.findByFirebaseUid(firebaseUser.firebaseUid())).thenReturn(Optional.of(viewer));
		when(neo4jRepository.findViewerProfile(1)).thenReturn(new ViewerProfile(
				1, Set.of("java"), Set.of("dp"), Set.of("java", "dp"), 2.0, Set.of(10), Set.of()));
		when(scoringCacheService.getOrRefreshMaxes()).thenReturn(
				new MaxSnapshot(new ScoringMaxes(10L, 5L, 20L, 15L, 10L, 50L), 5L));

		PostCandidate postCand = new PostCandidate(100, Instant.now().toEpochMilli(), 20, 10, List.of("java"), 3L, 1L, false, true);
		PostCandidate hiddenPostCand = new PostCandidate(101, Instant.now().toEpochMilli(), 20, 99, List.of(), 1L, 0L, false, false);
		PuzzleCandidate puzzleCand = new PuzzleCandidate(200, 2, Instant.now().toEpochMilli(), 10, List.of("dp"), 5L, 3L, false, true, false);
		UserCandidate userCand = new UserCandidate(20, 10L, 0L, 1L, 4, 1L, 2, true);
		CommunityCandidate commCand = new CommunityCandidate(10, List.of("java"), 2L, 30L, 1L);

		// Batch 25 phân bổ (11, 10, 2, 2): nếu trả về ít hơn hạn mức ở cả 4 nhóm, exhausted phải là true ngay.
		when(neo4jRepository.findPostCandidates(eq(1), anyList(), eq(11))).thenReturn(List.of(postCand, hiddenPostCand));
		when(neo4jRepository.findPuzzleCandidates(eq(1), anyList(), eq(10))).thenReturn(List.of(puzzleCand));
		when(neo4jRepository.findUserCandidates(eq(1), anyList(), eq(2))).thenReturn(List.of(userCand));
		when(neo4jRepository.findCommunityCandidates(eq(1), anyList(), eq(2))).thenReturn(List.of(commCand));

		when(postRepository.countPuzzlePostsByPuzzleIds(List.of(200))).thenReturn(List.<Object[]>of(new Object[] { 200, 3L }));

		PostDTO visibleDto = new PostDTO(100, 10, 20, "user20", null, "Title", "Body", Instant.now(), null, false);
		PostDTO privateDto = new PostDTO(101, 99, 20, "user20", null, "Hidden", "Secret", Instant.now(), null, false);
		when(postRepository.findFeedPostsByIds(anyList())).thenReturn(List.of(visibleDto, privateDto));
		when(reactionService.summariesFor(anyList(), eq(1))).thenReturn(Map.of(100, ReactionSummaryDTO.empty()));
		Attachment imgAtt = new Attachment(100, "https://cdn.example/img.png", AttachmentType.IMAGE, "img.png", 1024L);
		when(attachmentRepository.findByPostIdInOrderByIdAsc(anyList())).thenReturn(List.of(imgAtt));
		when(postTagLinkRepository.findTagNamesByPostIds(anyList()))
				.thenReturn(List.<Object[]>of(new Object[] { 100, "java" }));

		CommunityDTO commDto = CommunityDTO.of(publicComm, 30L, true, false);
		when(communityRepository.findViewableByIds(anyList(), eq(1))).thenReturn(List.of(commDto));

		Puzzle puzzleEntity = new Puzzle(suggestedUser, publicComm, PuzzleDifficulty.MEDIUM, "Two Sum", "Find pair");
		ReflectionTestUtils.setField(puzzleEntity, "id", 200);
		when(puzzleRepository.findAllWithCommunityAndAuthorByIdIn(anyList())).thenReturn(List.of(puzzleEntity));
		when(puzzleService.toDTOs(List.of(puzzleEntity))).thenReturn(List.of(PuzzleDTO.from(puzzleEntity)));
		when(userRepository.findAllById(anyList())).thenReturn(List.of(suggestedUser, inactiveUser));

		HomeFeedRequest req = new HomeFeedRequest("fixed-seed", List.of(), List.of(), List.of(), List.of(), 25, true);
		HomeFeedResponse response = homeService.getFeed(firebaseUser, req);

		assertThat(response.seed()).isEqualTo("fixed-seed");
		assertThat(response.exhausted()).isTrue();
		assertThat(response.posts()).hasSize(1);
		assertThat(response.posts().getFirst().post().images()).containsExactly("https://cdn.example/img.png");
		assertThat(response.posts().getFirst().communityName()).isEqualTo("algo-club");
		assertThat(response.posts().getFirst().tags()).containsExactly("java");
		assertThat(response.puzzles()).hasSize(1);
		assertThat(response.users()).extracting(HomeUserSuggestionDTO::id).containsExactly(20);
		assertThat(response.communities()).extracting(CommunityDTO::id).containsExactly(10);
		assertThat(response.trace()).isNotNull();
		assertThat(response.trace().types()).containsKeys("post", "puzzle", "user", "community");
	}

	@Test
	void getFeed_keepsExhaustedFalseWhenPoolHitsLimitAndReturnsTraceNullWithoutDebug() {
		AuthenticatedFirebaseUser firebaseUser = TestData.firebaseUser();
		User viewer = TestData.user(1);
		User u20 = TestData.user(20);
		User u21 = TestData.user(21);

		when(userRepository.findByFirebaseUid(firebaseUser.firebaseUid())).thenReturn(Optional.of(viewer));
		when(neo4jRepository.findViewerProfile(1)).thenReturn(
				new ViewerProfile(1, Set.of(), Set.of(), Set.of(), 0.0, Set.of(), Set.of()));
		when(scoringCacheService.getOrRefreshMaxes()).thenReturn(
				new MaxSnapshot(new ScoringMaxes(1L, 1L, 1L, 1L, 1L, 1L), 1L));

		when(neo4jRepository.findPostCandidates(eq(1), anyList(), anyInt())).thenReturn(List.of());
		when(neo4jRepository.findPuzzleCandidates(eq(1), anyList(), anyInt())).thenReturn(List.of());
		when(neo4jRepository.findUserCandidates(eq(1), anyList(), eq(2))).thenReturn(List.of(
				new UserCandidate(20, 5L, 0L, 0L, 1, 0L, 1, false),
				new UserCandidate(21, 4L, 0L, 0L, 1, 0L, 1, false)));
		when(neo4jRepository.findCommunityCandidates(eq(1), anyList(), eq(2))).thenReturn(List.of());
		when(userRepository.findAllById(anyList())).thenReturn(List.of(u20, u21));

		HomeFeedResponse response = homeService.getFeed(
				firebaseUser,
				new HomeFeedRequest(null, null, null, null, null, 25, false));

		assertThat(response.seed()).hasSize(12);
		assertThat(response.exhausted()).isFalse();
		assertThat(response.trace()).isNull();
		assertThat(response.users()).hasSize(2);
	}

	@Test
	void getSidebar_and_allocateBatchLimits_returnExpectedSlices() {
		Community comm = TestData.community(10, "algo-club", true, 3);
		Instant now = Instant.now();
		Contest ongoing = new Contest(comm, "Live Round", "desc", null, now.minusSeconds(600), now.plusSeconds(3600));
		ReflectionTestUtils.setField(ongoing, "id", 1);
		Contest upcoming = new Contest(comm, "Next Round", "desc", null, now.plusSeconds(3600), now.plusSeconds(7200));
		ReflectionTestUtils.setField(upcoming, "id", 2);

		when(contestRepository.findUpcomingContests(any(Instant.class), eq(PageRequest.of(0, 2))))
				.thenReturn(List.of(ongoing, upcoming));
		when(neo4jRepository.findTrendingTags("puzzle", 6)).thenReturn(List.of(new TagCountDTO("dp", 5L)));
		when(neo4jRepository.findTrendingTags("post", 6)).thenReturn(List.of(new TagCountDTO("java", 8L)));

		HomeSidebarResponse sidebar = homeService.getSidebar();

		assertThat(sidebar.upcomingContests()).hasSize(2);
		assertThat(sidebar.upcomingContests().get(0).status()).isEqualTo("OPEN");
		assertThat(sidebar.upcomingContests().get(1).status()).isEqualTo("UPCOMING");
		assertThat(sidebar.trendingPuzzleTags()).containsExactly(new TagCountDTO("dp", 5L));
		assertThat(sidebar.trendingPostTags()).containsExactly(new TagCountDTO("java", 8L));

		assertThat(HomeService.allocateBatchLimits(25)).isEqualTo(new BatchLimits(11, 10, 2, 2));
		assertThat(HomeService.allocateBatchLimits(50)).isEqualTo(new BatchLimits(20, 20, 5, 5));
		assertThat(HomeService.allocateBatchLimits(100)).isEqualTo(new BatchLimits(40, 40, 10, 10));
	}
}
