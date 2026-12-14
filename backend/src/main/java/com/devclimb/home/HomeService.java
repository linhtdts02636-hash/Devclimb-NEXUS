package com.devclimb.home;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.CommunityDTO;
import com.devclimb.community.CommunityRepository;
import com.devclimb.contest.Contest;
import com.devclimb.contest.ContestRepository;
import com.devclimb.home.HomeSidebarResponse.MinimizedContestDTO;
import com.devclimb.home.HomeSidebarResponse.TagCountDTO;
import com.devclimb.home.RecommendationModels.CommunityCandidate;
import com.devclimb.home.RecommendationModels.PostCandidate;
import com.devclimb.home.RecommendationModels.PuzzleCandidate;
import com.devclimb.home.RecommendationModels.ScoredCandidate;
import com.devclimb.home.RecommendationModels.ScoringMaxes;
import com.devclimb.home.RecommendationModels.UserCandidate;
import com.devclimb.home.RecommendationModels.ViewerProfile;
import com.devclimb.home.RecommendationTraceDTO.TypeTraceDTO;
import com.devclimb.home.ScoringCacheService.MaxSnapshot;
import com.devclimb.home.WeightedSampler.SampleResult;
import com.devclimb.post.PostDTO;
import com.devclimb.post.PostRepository;
import com.devclimb.posttag.PostTagLinkRepository;
import com.devclimb.puzzle.Puzzle;
import com.devclimb.puzzle.PuzzleDTO;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.puzzle.PuzzleService;
import com.devclimb.reaction.ReactionService;
import com.devclimb.reaction.ReactionSummaryDTO;
import com.devclimb.upload.Attachment;
import com.devclimb.upload.AttachmentDTO;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.upload.AttachmentType;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

// Điều phối truy xuất ứng viên Neo4j, xếp hạng theo seed và nạp dữ liệu chi tiết từ PostgreSQL cho /api/home.
@Service
public class HomeService {

	private static final Logger log = LoggerFactory.getLogger(HomeService.class);
	private static final int DEFAULT_BATCH_SIZE = 25;
	private static final int MAX_BATCH_SIZE = 250;
	private static final int SIDEBAR_CONTEST_LIMIT = 2;
	private static final int SIDEBAR_TAG_LIMIT = 6;
	// Dùng virtual thread (Java 21) để chạy song song các truy vấn Neo4j và pha hydrate PostgreSQL độc lập.
	private static final ExecutorService IO_EXECUTOR = Executors.newVirtualThreadPerTaskExecutor();

	private final Neo4jRecommendationRepository neo4jRepository;
	private final RecommendationScorer scorer;
	private final WeightedSampler sampler;
	private final UserRepository userRepository;
	private final PostRepository postRepository;
	private final PostTagLinkRepository postTagLinkRepository;
	private final ReactionService reactionService;
	private final AttachmentRepository attachmentRepository;
	private final PuzzleRepository puzzleRepository;
	private final PuzzleService puzzleService;
	private final CommunityRepository communityRepository;
	private final ContestRepository contestRepository;
	private final ScoringCacheService scoringCacheService;

	public HomeService(
			Neo4jRecommendationRepository neo4jRepository,
			RecommendationScorer scorer,
			WeightedSampler sampler,
			UserRepository userRepository,
			PostRepository postRepository,
			PostTagLinkRepository postTagLinkRepository,
			ReactionService reactionService,
			AttachmentRepository attachmentRepository,
			PuzzleRepository puzzleRepository,
			PuzzleService puzzleService,
			CommunityRepository communityRepository,
			ContestRepository contestRepository,
			ScoringCacheService scoringCacheService) {
		this.neo4jRepository = neo4jRepository;
		this.scorer = scorer;
		this.sampler = sampler;
		this.userRepository = userRepository;
		this.postRepository = postRepository;
		this.postTagLinkRepository = postTagLinkRepository;
		this.reactionService = reactionService;
		this.attachmentRepository = attachmentRepository;
		this.puzzleRepository = puzzleRepository;
		this.puzzleService = puzzleService;
		this.communityRepository = communityRepository;
		this.contestRepository = contestRepository;
		this.scoringCacheService = scoringCacheService;
	}

	// Không bọc @Transactional quanh toàn hàm để chạy song song Neo4j/PostgreSQL và cho phép ghi bảng cache.
	public HomeFeedResponse getFeed(AuthenticatedFirebaseUser firebaseUser, HomeFeedRequest request) {
		User viewer = userRepository.findByFirebaseUid(firebaseUser.firebaseUid())
				.orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));
		int viewerId = viewer.getId();
		String seed = resolveSeed(request.seed());
		boolean includeTrace = request.isDebug();
		int batchSize = request.safeBatchSize(DEFAULT_BATCH_SIZE, MAX_BATCH_SIZE);
		BatchLimits limits = allocateBatchLimits(batchSize);
		long startNs = System.nanoTime();
		long nowMs = System.currentTimeMillis();

		// Chạy song song 5 truy vấn Neo4j và tra cứu/làm mới bảng cache 1 giờ trên virtual thread.
		CompletableFuture<ViewerProfile> profileFuture = CompletableFuture.supplyAsync(
				() -> neo4jRepository.findViewerProfile(viewerId), IO_EXECUTOR);
		CompletableFuture<MaxSnapshot> maxSnapshotFuture = CompletableFuture.supplyAsync(
				scoringCacheService::getOrRefreshMaxes, IO_EXECUTOR);
		CompletableFuture<List<PostCandidate>> postPoolFuture = CompletableFuture.supplyAsync(
				() -> neo4jRepository.findPostCandidates(viewerId, request.safeSeenPostIds(), limits.posts()),
				IO_EXECUTOR);
		CompletableFuture<List<PuzzleCandidate>> puzzlePoolFuture = CompletableFuture.supplyAsync(
				() -> neo4jRepository.findPuzzleCandidates(viewerId, request.safeSeenPuzzleIds(), limits.puzzles()),
				IO_EXECUTOR);
		CompletableFuture<List<UserCandidate>> userPoolFuture = CompletableFuture.supplyAsync(
				() -> neo4jRepository.findUserCandidates(viewerId, request.safeSeenUserIds(), limits.users()),
				IO_EXECUTOR);
		CompletableFuture<List<CommunityCandidate>> communityPoolFuture = CompletableFuture.supplyAsync(
				() -> neo4jRepository.findCommunityCandidates(viewerId, request.safeSeenCommunityIds(), limits.communities()),
				IO_EXECUTOR);

		awaitAll(profileFuture, maxSnapshotFuture, postPoolFuture, puzzlePoolFuture, userPoolFuture, communityPoolFuture);
		long neo4jDoneNs = System.nanoTime();

		ViewerProfile profile = profileFuture.join();
		MaxSnapshot maxSnapshot = maxSnapshotFuture.join();
		ScoringMaxes maxes = maxSnapshot.maxes();
		long maxPuzzleComments = maxSnapshot.maxPuzzleComments();
		List<PostCandidate> postPool = postPoolFuture.join();
		List<PuzzleCandidate> puzzlePool = puzzlePoolFuture.join();
		List<UserCandidate> userPool = userPoolFuture.join();
		List<CommunityCandidate> communityPool = communityPoolFuture.join();

		Map<Integer, Long> puzzleCommentsById = loadPuzzleCommentCounts(puzzlePool);
		long maxLikedByViewerOnUser = Math.max(1L, userPool.stream()
				.mapToLong(UserCandidate::likedPostCountByViewer).max().orElse(1L));
		long maxLikedInCommunityPool = Math.max(1L, communityPool.stream()
				.mapToLong(CommunityCandidate::likedPostsInCommunity).max().orElse(1L));

		List<ScoredCandidate<PostCandidate>> scoredPosts = postPool.stream()
				.map(candidate -> scorer.scorePost(candidate, profile, maxes, nowMs))
				.toList();
		List<ScoredCandidate<PuzzleCandidate>> scoredPuzzles = puzzlePool.stream()
				.map(candidate -> scorer.scorePuzzle(
						candidate,
						profile,
						maxes,
						puzzleCommentsById.getOrDefault(candidate.id(), 0L),
						maxPuzzleComments,
						nowMs))
				.toList();
		List<ScoredCandidate<UserCandidate>> scoredUsers = userPool.stream()
				.map(candidate -> scorer.scoreUser(candidate, profile, maxes, maxLikedByViewerOnUser))
				.toList();
		List<ScoredCandidate<CommunityCandidate>> scoredCommunities = communityPool.stream()
				.map(candidate -> scorer.scoreCommunity(candidate, profile, maxes, maxLikedInCommunityPool))
				.toList();

		SampleResult<PostCandidate> rankedPosts = sampler.rankAndSort(seed, "post", scoredPosts, includeTrace);
		SampleResult<PuzzleCandidate> rankedPuzzles = sampler.rankAndSort(seed, "puzzle", scoredPuzzles, includeTrace);
		SampleResult<UserCandidate> rankedUsers = sampler.rankAndSort(seed, "user", scoredUsers, includeTrace);
		SampleResult<CommunityCandidate> rankedCommunities = sampler.rankAndSort(
				seed, "community", scoredCommunities, includeTrace);

		long hydrateStartNs = System.nanoTime();
		// Chạy song song 4 nhánh hydrate PostgreSQL độc lập trên virtual thread để giảm thời gian chờ mạng tuần tự.
		CompletableFuture<List<HomePostItemDTO>> postsFuture = CompletableFuture.supplyAsync(
				() -> hydratePosts(rankedPosts.rankedItems(), viewerId), IO_EXECUTOR);
		CompletableFuture<List<PuzzleDTO>> puzzlesFuture = CompletableFuture.supplyAsync(
				() -> hydratePuzzles(rankedPuzzles.rankedItems()), IO_EXECUTOR);
		CompletableFuture<List<HomeUserSuggestionDTO>> usersFuture = CompletableFuture.supplyAsync(
				() -> hydrateUsers(rankedUsers.rankedItems()), IO_EXECUTOR);
		CompletableFuture<List<CommunityDTO>> communitiesFuture = CompletableFuture.supplyAsync(
				() -> hydrateCommunities(rankedCommunities.rankedItems(), viewerId), IO_EXECUTOR);

		awaitAll(postsFuture, puzzlesFuture, usersFuture, communitiesFuture);
		long hydrateDoneNs = System.nanoTime();

		List<HomePostItemDTO> posts = postsFuture.join();
		List<PuzzleDTO> puzzles = puzzlesFuture.join();
		List<HomeUserSuggestionDTO> users = usersFuture.join();
		List<CommunityDTO> communities = communitiesFuture.join();

		// Đánh dấu hết dữ liệu ngay ở batch cuối nếu mọi nhóm đều trả về ít hơn giới hạn phân bổ.
		boolean hasMoreCandidates = (limits.posts() > 0 && postPool.size() >= limits.posts())
				|| (limits.puzzles() > 0 && puzzlePool.size() >= limits.puzzles())
				|| (limits.users() > 0 && userPool.size() >= limits.users())
				|| (limits.communities() > 0 && communityPool.size() >= limits.communities());
		boolean exhausted = !hasMoreCandidates
				|| (posts.isEmpty() && puzzles.isEmpty() && users.isEmpty() && communities.isEmpty());
		RecommendationTraceDTO trace = buildTrace(
				includeTrace,
				seed,
				nowMs,
				rankedPosts.trace(),
				rankedPuzzles.trace(),
				rankedUsers.trace(),
				rankedCommunities.trace());

		if (log.isDebugEnabled()) {
			long totalMs = (System.nanoTime() - startNs) / 1_000_000;
			long neo4jMs = (neo4jDoneNs - startNs) / 1_000_000;
			long hydrateMs = (hydrateDoneNs - hydrateStartNs) / 1_000_000;
			log.debug("HomeService.getFeed viewer={} batchSize={} total={}ms neo4jParallel={}ms hydrateParallel={}ms",
					viewerId, batchSize, totalMs, neo4jMs, hydrateMs);
		}
		return new HomeFeedResponse(seed, posts, puzzles, users, communities, exhausted, trace);
	}

	@Transactional(readOnly = true)
	public HomeSidebarResponse getSidebar() {
		Instant now = Instant.now();
		List<MinimizedContestDTO> upcomingContests = contestRepository
				.findUpcomingContests(now, PageRequest.of(0, SIDEBAR_CONTEST_LIMIT))
				.stream()
				.map(contest -> toMinimizedContest(contest, now))
				.toList();
		List<TagCountDTO> trendingPuzzleTags = neo4jRepository.findTrendingTags("puzzle", SIDEBAR_TAG_LIMIT);
		List<TagCountDTO> trendingPostTags = neo4jRepository.findTrendingTags("post", SIDEBAR_TAG_LIMIT);
		return new HomeSidebarResponse(upcomingContests, trendingPuzzleTags, trendingPostTags);
	}

	private List<HomePostItemDTO> hydratePosts(List<PostCandidate> ranked, int viewerId) {
		if (ranked.isEmpty()) {
			return List.of();
		}
		List<Integer> postIds = ranked.stream().map(PostCandidate::id).toList();
		Map<Integer, PostDTO> postById = postRepository.findFeedPostsByIds(postIds).stream()
				.collect(Collectors.toMap(PostDTO::id, Function.identity()));
		if (postById.isEmpty()) {
			return List.of();
		}

		List<Integer> foundIds = new ArrayList<>(postById.keySet());
		// Lọc cộng đồng riêng tư mà người xem không tham gia bằng CommunityRepository.findViewableByIds.
		List<Integer> communityIds = postById.values().stream()
				.map(PostDTO::communityId)
				.filter(id -> id != null)
				.distinct()
				.toList();

		// Chạy song song 5 truy vấn làm giàu bài viết (cảm xúc, tệp đính kèm, tag, tên cộng đồng, số comment).
		CompletableFuture<Map<Integer, ReactionSummaryDTO>> reactionsFuture = CompletableFuture.supplyAsync(
				() -> reactionService.summariesFor(foundIds, viewerId), IO_EXECUTOR);
		CompletableFuture<Map<Integer, List<Attachment>>> attachmentsFuture = CompletableFuture.supplyAsync(
				() -> attachmentRepository.findByPostIdInOrderByIdAsc(foundIds).stream()
						.collect(Collectors.groupingBy(Attachment::getPostId)),
				IO_EXECUTOR);
		CompletableFuture<Map<Integer, List<String>>> tagsFuture = CompletableFuture.supplyAsync(() -> {
			Map<Integer, List<String>> tags = new HashMap<>();
			for (Object[] row : postTagLinkRepository.findTagNamesByPostIds(foundIds)) {
				tags.computeIfAbsent((Integer) row[0], key -> new ArrayList<>())
						.add((String) row[1]);
			}
			return tags;
		}, IO_EXECUTOR);
		CompletableFuture<Map<Integer, CommunityDTO>> communitiesFuture = communityIds.isEmpty()
				? CompletableFuture.completedFuture(Map.of())
				: CompletableFuture.supplyAsync(
						() -> communityRepository.findViewableByIds(communityIds, viewerId).stream()
								.collect(Collectors.toMap(CommunityDTO::id, Function.identity())),
						IO_EXECUTOR);
		CompletableFuture<Map<Integer, Long>> commentCountsFuture = CompletableFuture.supplyAsync(
				() -> loadPostCommentCounts(foundIds), IO_EXECUTOR);

		awaitAll(reactionsFuture, attachmentsFuture, tagsFuture, communitiesFuture, commentCountsFuture);
		Map<Integer, ReactionSummaryDTO> reactions = reactionsFuture.join();
		Map<Integer, List<Attachment>> attachmentsByPost = attachmentsFuture.join();
		Map<Integer, List<String>> tagsByPost = tagsFuture.join();
		Map<Integer, CommunityDTO> communityById = communitiesFuture.join();
		Map<Integer, Long> commentCountsByPost = commentCountsFuture.join();

		List<HomePostItemDTO> result = new ArrayList<>();
		for (PostCandidate candidate : ranked) {
			PostDTO base = postById.get(candidate.id());
			if (base == null) {
				continue;
			}
			CommunityDTO community = base.communityId() != null ? communityById.get(base.communityId()) : null;
			if (base.communityId() != null && community == null) {
				continue;
			}
			PostDTO enriched = withAttachments(base, attachmentsByPost.getOrDefault(base.id(), List.of()))
					.withReaction(reactions.get(base.id()))
					.withCommentCount(commentCountsByPost.getOrDefault(base.id(), 0L));
			result.add(new HomePostItemDTO(
					enriched,
					community != null ? community.name() : null,
					community != null ? community.imageUrl() : null,
					tagsByPost.getOrDefault(base.id(), List.of())));
		}
		return result;
	}

	private List<PuzzleDTO> hydratePuzzles(List<PuzzleCandidate> ranked) {
		if (ranked.isEmpty()) {
			return List.of();
		}
		List<Integer> puzzleIds = ranked.stream().map(PuzzleCandidate::id).toList();
		List<Puzzle> puzzles = puzzleRepository.findAllWithCommunityAndAuthorByIdIn(puzzleIds);
		Map<Integer, PuzzleDTO> dtoById = puzzleService.toDTOs(puzzles).stream()
				.collect(Collectors.toMap(PuzzleDTO::id, Function.identity()));

		List<PuzzleDTO> ordered = new ArrayList<>(dtoById.size());
		for (PuzzleCandidate candidate : ranked) {
			PuzzleDTO dto = dtoById.get(candidate.id());
			if (dto != null) {
				ordered.add(dto);
			}
		}
		return ordered;
	}

	private List<HomeUserSuggestionDTO> hydrateUsers(List<UserCandidate> ranked) {
		if (ranked.isEmpty()) {
			return List.of();
		}
		List<Integer> userIds = ranked.stream().map(UserCandidate::id).toList();
		Map<Integer, User> userById = userRepository.findAllById(userIds).stream()
				.filter(User::isActive)
				.collect(Collectors.toMap(User::getId, Function.identity()));

		List<HomeUserSuggestionDTO> ordered = new ArrayList<>(userById.size());
		for (UserCandidate candidate : ranked) {
			User user = userById.get(candidate.id());
			if (user != null) {
				ordered.add(new HomeUserSuggestionDTO(
						user.getId(),
						user.getName(),
						user.getImageUrl(),
						candidate.followerCount(),
						candidate.solvedCount(),
						candidate.followsViewer()));
			}
		}
		return ordered;
	}

	private List<CommunityDTO> hydrateCommunities(List<CommunityCandidate> ranked, int viewerId) {
		if (ranked.isEmpty()) {
			return List.of();
		}
		List<Integer> communityIds = ranked.stream().map(CommunityCandidate::id).toList();
		Map<Integer, CommunityDTO> byId = communityRepository.findViewableByIds(communityIds, viewerId)
				.stream()
				.collect(Collectors.toMap(CommunityDTO::id, Function.identity()));

		List<CommunityDTO> ordered = new ArrayList<>(byId.size());
		for (CommunityCandidate candidate : ranked) {
			CommunityDTO dto = byId.get(candidate.id());
			if (dto != null) {
				ordered.add(dto);
			}
		}
		return ordered;
	}

	private Map<Integer, Long> loadPuzzleCommentCounts(List<PuzzleCandidate> puzzlePool) {
		if (puzzlePool.isEmpty()) {
			return Map.of();
		}
		List<Integer> puzzleIds = puzzlePool.stream().map(PuzzleCandidate::id).toList();
		Map<Integer, Long> counts = new HashMap<>();
		for (Object[] row : postRepository.countPuzzlePostsByPuzzleIds(puzzleIds)) {
			counts.put((Integer) row[0], ((Number) row[1]).longValue());
		}
		return counts;
	}

	// Đếm comment/reply của post gốc bằng batch, dùng cùng nguồn PostgreSQL với PostService
	// để số hiển thị trên Home feed khớp với trang chi tiết bài viết.
	private Map<Integer, Long> loadPostCommentCounts(List<Integer> postIds) {
		if (postIds.isEmpty()) {
			return Map.of();
		}
		Map<Integer, Long> counts = new HashMap<>();
		for (Object[] row : postRepository.countCommentsByRootPostIds(postIds)) {
			counts.put(((Number) row[0]).intValue(), ((Number) row[1]).longValue());
		}
		return counts;
	}

	private static PostDTO withAttachments(PostDTO post, List<Attachment> attachments) {
		if (attachments.isEmpty()) {
			return post;
		}
		List<String> images = attachments.stream()
				.filter(att -> att.getType() == AttachmentType.IMAGE)
				.map(Attachment::getUrl)
				.toList();
		List<AttachmentDTO> files = attachments.stream()
				.filter(att -> att.getType() != AttachmentType.IMAGE)
				.map(AttachmentDTO::of)
				.toList();
		return post.withAttachments(images, files);
	}

	private static MinimizedContestDTO toMinimizedContest(Contest contest, Instant now) {
		String status = contest.getStartTime().isAfter(now) ? "UPCOMING" : "OPEN";
		return new MinimizedContestDTO(
				contest.getId(),
				contest.getTitle(),
				status,
				contest.getStartTime(),
				contest.getEndTime(),
				contest.getBanner());
	}

	private static RecommendationTraceDTO buildTrace(
			boolean includeTrace,
			String seed,
			long nowMs,
			TypeTraceDTO postTrace,
			TypeTraceDTO puzzleTrace,
			TypeTraceDTO userTrace,
			TypeTraceDTO communityTrace) {
		if (!includeTrace) {
			return null;
		}
		Map<String, TypeTraceDTO> types = new LinkedHashMap<>();
		types.put("post", postTrace);
		types.put("puzzle", puzzleTrace);
		types.put("user", userTrace);
		types.put("community", communityTrace);
		return new RecommendationTraceDTO(seed, nowMs, types);
	}

	private static String resolveSeed(String requestedSeed) {
		if (requestedSeed != null && !requestedSeed.isBlank()) {
			return requestedSeed.trim();
		}
		return UUID.randomUUID().toString().replace("-", "").substring(0, 12);
	}

	// Phân bổ tổng kích thước batch theo tỷ lệ 40% bài viết, 40% puzzle, 10% người dùng, 10% cộng đồng.
	static BatchLimits allocateBatchLimits(int batchSize) {
		int posts = (batchSize * 40) / 100;
		int puzzles = (batchSize * 40) / 100;
		int users = (batchSize * 10) / 100;
		int communities = (batchSize * 10) / 100;

		int remainder = batchSize - (posts + puzzles + users + communities);
		if (remainder > 0) {
			int extraPosts = (remainder + 1) / 2;
			posts += extraPosts;
			puzzles += remainder - extraPosts;
		}
		return new BatchLimits(posts, puzzles, users, communities);
	}

	// Chờ toàn bộ tác vụ song song hoàn tất và bóc tách ngoại lệ gốc nếu có lỗi.
	private static void awaitAll(CompletableFuture<?>... futures) {
		try {
			CompletableFuture.allOf(futures).join();
		} catch (CompletionException ex) {
			if (ex.getCause() instanceof RuntimeException runtimeEx) {
				throw runtimeEx;
			}
			throw ex;
		}
	}

	record BatchLimits(int posts, int puzzles, int users, int communities) {
	}
}
