package com.devclimb.home;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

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

	private static final int POST_POOL_LIMIT = 100;
	private static final int PUZZLE_POOL_LIMIT = 100;
	private static final int USER_POOL_LIMIT = 20;
	private static final int COMMUNITY_POOL_LIMIT = 20;
	private static final int SIDEBAR_CONTEST_LIMIT = 3;
	private static final int SIDEBAR_TAG_LIMIT = 6;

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
			ContestRepository contestRepository) {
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
	}

	// Không lưu cache phía server: xếp hạng toàn bộ ứng viên hợp lệ theo seed để frontend tự cache tối đa 1000 mục.
	@Transactional(readOnly = true)
	public HomeFeedResponse getFeed(AuthenticatedFirebaseUser firebaseUser, HomeFeedRequest request) {
		User viewer = userRepository.findByFirebaseUid(firebaseUser.firebaseUid())
				.orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));
		int viewerId = viewer.getId();
		String seed = resolveSeed(request.seed());
		boolean includeTrace = request.isDebug();
		long nowMs = System.currentTimeMillis();

		// Nạp toàn bộ ngưỡng max từ Neo4j và Postgres một lần trước khi chấm điểm hàng loạt.
		ViewerProfile profile = neo4jRepository.findViewerProfile(viewerId);
		ScoringMaxes maxes = neo4jRepository.findScoringMaxes();

		List<PostCandidate> postPool = neo4jRepository.findPostCandidates(
				viewerId, request.safeSeenPostIds(), POST_POOL_LIMIT);
		List<PuzzleCandidate> puzzlePool = neo4jRepository.findPuzzleCandidates(
				viewerId, request.safeSeenPuzzleIds(), PUZZLE_POOL_LIMIT);
		List<UserCandidate> userPool = neo4jRepository.findUserCandidates(
				viewerId, request.safeSeenUserIds(), USER_POOL_LIMIT);
		List<CommunityCandidate> communityPool = neo4jRepository.findCommunityCandidates(
				viewerId, request.safeSeenCommunityIds(), COMMUNITY_POOL_LIMIT);

		Map<Integer, Long> puzzleCommentsById = loadPuzzleCommentCounts(puzzlePool);
		long maxPuzzleComments = Math.max(1L, postRepository.findMaxPuzzlePostCount());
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

		// Đọc chi tiết hiển thị từ PostgreSQL theo đúng thứ tự đã xếp hạng ở Neo4j/Java.
		List<HomePostItemDTO> posts = hydratePosts(rankedPosts.rankedItems(), viewerId);
		List<PuzzleDTO> puzzles = hydratePuzzles(rankedPuzzles.rankedItems());
		List<HomeUserSuggestionDTO> users = hydrateUsers(rankedUsers.rankedItems());
		List<CommunityDTO> communities = hydrateCommunities(rankedCommunities.rankedItems(), viewerId);

		boolean exhausted = posts.isEmpty() && puzzles.isEmpty() && users.isEmpty() && communities.isEmpty();
		RecommendationTraceDTO trace = buildTrace(
				includeTrace,
				seed,
				nowMs,
				rankedPosts.trace(),
				rankedPuzzles.trace(),
				rankedUsers.trace(),
				rankedCommunities.trace());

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
		Map<Integer, ReactionSummaryDTO> reactions = reactionService.summariesFor(foundIds, viewerId);
		Map<Integer, List<Attachment>> attachmentsByPost = attachmentRepository
				.findByPostIdInOrderByIdAsc(foundIds)
				.stream()
				.collect(Collectors.groupingBy(Attachment::getPostId));

		Map<Integer, List<String>> tagsByPost = new HashMap<>();
		for (Object[] row : postTagLinkRepository.findTagNamesByPostIds(foundIds)) {
			tagsByPost.computeIfAbsent((Integer) row[0], key -> new ArrayList<>())
					.add((String) row[1]);
		}

		// Lọc cộng đồng riêng tư mà người xem không tham gia bằng CommunityRepository.findViewableByIds.
		List<Integer> communityIds = postById.values().stream()
				.map(PostDTO::communityId)
				.filter(id -> id != null)
				.distinct()
				.toList();
		Map<Integer, String> communityNameById = communityIds.isEmpty()
				? Map.of()
				: communityRepository.findViewableByIds(communityIds, viewerId).stream()
						.collect(Collectors.toMap(CommunityDTO::id, CommunityDTO::name));

		List<HomePostItemDTO> result = new ArrayList<>();
		for (PostCandidate candidate : ranked) {
			PostDTO base = postById.get(candidate.id());
			if (base == null) {
				continue;
			}
			if (base.communityId() != null && !communityNameById.containsKey(base.communityId())) {
				continue;
			}
			PostDTO enriched = withAttachments(base, attachmentsByPost.getOrDefault(base.id(), List.of()))
					.withReaction(reactions.get(base.id()));
			String communityName = base.communityId() != null ? communityNameById.get(base.communityId()) : null;
			result.add(new HomePostItemDTO(
					enriched,
					communityName,
					tagsByPost.getOrDefault(base.id(), List.of())));
		}
		return result;
	}

	private List<PuzzleDTO> hydratePuzzles(List<PuzzleCandidate> ranked) {
		if (ranked.isEmpty()) {
			return List.of();
		}
		List<Integer> puzzleIds = ranked.stream().map(PuzzleCandidate::id).toList();
		List<Puzzle> puzzles = puzzleRepository.findAllById(puzzleIds);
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
						candidate.communityCount(),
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
}
