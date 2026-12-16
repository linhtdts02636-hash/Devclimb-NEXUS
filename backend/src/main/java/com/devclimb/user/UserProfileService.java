package com.devclimb.user;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.devclimb.achievement.AchievementRepository;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.notification.NotificationEvent;
import com.devclimb.notification.NotificationKind;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.contest.Contest;
import com.devclimb.contest.ContestDTO;
import com.devclimb.contest.ContestRepository;
import com.devclimb.contest.ContestService;
import com.devclimb.contest.UserContestRepository;
import com.devclimb.puzzle.Puzzle;
import com.devclimb.puzzle.PuzzleDTO;
import com.devclimb.puzzle.PuzzleDifficulty;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.puzzle.PuzzleService;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.upload.ImageUploadService;
import com.devclimb.user.UserProfileOverviewDTO.BreakdownItemDTO;
import com.devclimb.user.UserProfileOverviewDTO.HeatmapEntryDTO;
import com.devclimb.user.UserProfileOverviewDTO.OverviewStatsDTO;
import com.devclimb.user.UserProfileOverviewDTO.TagCountDTO;
import com.devclimb.user.UserProfileOverviewDTO.UserAchievementDTO;

@Service
public class UserProfileService {

	private static final int RECENT_PUZZLES_LIMIT = 6;
	private static final int TOP_TAGS_LIMIT = 15;
	private static final int FOLLOWING_SIDEBAR_LIMIT = 20;
	private static final Set<Integer> ALLOWED_PAGE_SIZES = Set.of(10, 30, 50);

	private static final Map<String, String> LANGUAGE_COLORS = Map.of(
			"C++", "#6f93ff",
			"Python", "#4ad08a",
			"TypeScript", "#e7b44c",
			"Java", "#f08a6c",
			"JavaScript", "#ffffff",
			"PHP", "#5f5e58");

	private static final Map<String, String> DIFFICULTY_COLORS = Map.of(
			"EASY", "#4ad08a",
			"MEDIUM", "#e7b44c",
			"HARD", "#f08a6c");

	private final UserRepository userRepository;
	private final FollowRepository followRepository;
	private final SubmissionRepository submissionRepository;
	private final PuzzleRepository puzzleRepository;
	private final PuzzleService puzzleService;
	private final UserContestRepository userContestRepository;
	private final ContestRepository contestRepository;
	private final ContestService contestService;
	private final AchievementRepository achievementRepository;
	private final AuthenticationService authenticationService;
	private final ImageUploadService imageUploadService;
	private final NotificationPublisher notificationPublisher;

	public UserProfileService(
			UserRepository userRepository,
			FollowRepository followRepository,
			SubmissionRepository submissionRepository,
			PuzzleRepository puzzleRepository,
			PuzzleService puzzleService,
			UserContestRepository userContestRepository,
			ContestRepository contestRepository,
			ContestService contestService,
			AchievementRepository achievementRepository,
			AuthenticationService authenticationService,
			ImageUploadService imageUploadService,
			NotificationPublisher notificationPublisher) {
		this.notificationPublisher = notificationPublisher;
		this.userRepository = userRepository;
		this.followRepository = followRepository;
		this.submissionRepository = submissionRepository;
		this.puzzleRepository = puzzleRepository;
		this.puzzleService = puzzleService;
		this.userContestRepository = userContestRepository;
		this.contestRepository = contestRepository;
		this.contestService = contestService;
		this.achievementRepository = achievementRepository;
		this.authenticationService = authenticationService;
		this.imageUploadService = imageUploadService;
	}

	@Transactional(readOnly = true)
	public UserProfileDTO getProfile(Integer userId) {
		return getProfile(userId, null);
	}

	@Transactional(readOnly = true)
	public UserProfileDTO getProfile(Integer userId, AuthenticatedFirebaseUser firebaseUser) {
		User user = findUserOrThrow(userId);
		boolean following = false;
		if (firebaseUser != null) {
			try {
				User viewer = authenticationService.findCurrentUser(firebaseUser);
				if (viewer != null && !viewer.getId().equals(userId)) {
					following = followRepository.existsByIdFollowerIdAndIdFolloweeId(viewer.getId(), userId);
				}
			} catch (Exception ex) {
				// Không để lỗi xác thực làm sập endpoint xem hồ sơ
				following = false;
			}
		}
		return toProfileDTO(user, following);
	}

	// Danh sách người dùng mình đang theo dõi cho sidebar; chỉ lấy tối đa FOLLOWING_SIDEBAR_LIMIT người.
	@Transactional(readOnly = true)
	public List<UserSearchResultDTO> getFollowedUsers(AuthenticatedFirebaseUser firebaseUser) {
		User viewer = authenticationService.findCurrentUser(firebaseUser);
		return followRepository.findFollowedUsers(viewer.getId(), PageRequest.of(0, FOLLOWING_SIDEBAR_LIMIT));
	}

	// Theo dõi người dùng khác (idempotent).
	@Transactional
	public FollowStatusDTO followUser(Integer targetUserId, AuthenticatedFirebaseUser firebaseUser) {
		User follower = authenticationService.findCurrentUser(firebaseUser);
		requireUserExists(targetUserId);
		if (follower.getId().equals(targetUserId)) {
			throw new ApiException(ErrorCode.CANNOT_FOLLOW_SELF);
		}
		// Bấm theo dõi lặp lại không tạo dòng mới nên không được báo lại, nếu không có thể dùng để spam thông báo.
		boolean isNewFollow = followRepository.followUser(follower.getId(), targetUserId) > 0;
		if (isNewFollow) {
			notificationPublisher.publish(NotificationEvent.toUsers(NotificationKind.FOLLOW, follower.getId(),
					List.of(targetUserId), null, null, null));
		}
		return buildFollowStatus(targetUserId, true);
	}

	// Hủy theo dõi người dùng khác (idempotent).
	@Transactional
	public FollowStatusDTO unfollowUser(Integer targetUserId, AuthenticatedFirebaseUser firebaseUser) {
		User follower = authenticationService.findCurrentUser(firebaseUser);
		requireUserExists(targetUserId);
		followRepository.deleteByIdFollowerIdAndIdFolloweeId(follower.getId(), targetUserId);
		return buildFollowStatus(targetUserId, false);
	}

	@Transactional(readOnly = true)
	public void requireUserExists(Integer userId) {
		if (!userRepository.existsById(userId)) {
			throw new ApiException(ErrorCode.PROFILE_NOT_FOUND);
		}
	}

	@Transactional(readOnly = true)
	public UserProfileOverviewDTO getOverview(Integer userId, Integer requestedYear) {
		requireUserExists(userId);

		long totalRuns = submissionRepository.countTotalByUserId(userId);
		long acceptedRuns = submissionRepository.countAcceptedByUserId(userId);
		long solvedPuzzles = submissionRepository.countDistinctSolvedPuzzlesByUserId(userId);
		long contestsEntered = userContestRepository.countByIdUserId(userId);

		String acceptanceRate = totalRuns == 0
				? "0%"
				: String.format(Locale.US, "%.1f%%", (acceptedRuns * 100.0) / totalRuns);

		List<LocalDate> submissionDates = submissionRepository.findDistinctSubmissionDates(userId).stream()
				.map(LocalDate::parse)
				.toList();
		int[] streaks = computeStreaks(submissionDates);

		int currentYear = LocalDate.now(ZoneOffset.UTC).getYear();
		List<Integer> dbYears = submissionRepository.findDistinctSubmissionYears(userId);
		List<Integer> availableYears = new ArrayList<>();
		if (!dbYears.contains(currentYear)) {
			availableYears.add(currentYear);
		}
		availableYears.addAll(dbYears);

		int targetYear = requestedYear != null ? requestedYear : availableYears.get(0);
		if (!availableYears.contains(targetYear)) {
			availableYears.add(targetYear);
		}

		List<HeatmapEntryDTO> heatmap = submissionRepository.findHeatmapByUserIdAndYear(userId, targetYear).stream()
				.map(row -> new HeatmapEntryDTO(LocalDate.parse(String.valueOf(row[0])), ((Number) row[1]).longValue()))
				.toList();

		List<PuzzleDTO> recentPuzzles = loadPuzzlesInOrder(
				submissionRepository.findRecentSolvedPuzzleIds(userId, RECENT_PUZZLES_LIMIT));

		List<BreakdownItemDTO> languages = submissionRepository.findLanguageBreakdownByUserId(userId).stream()
				.map(row -> {
					String name = (String) row[0];
					long count = ((Number) row[1]).longValue();
					return new BreakdownItemDTO(name, count, LANGUAGE_COLORS.getOrDefault(name, "#6f93ff"));
				})
				.toList();

		Map<String, Long> diffCounts = new LinkedHashMap<>();
		diffCounts.put("EASY", 0L);
		diffCounts.put("MEDIUM", 0L);
		diffCounts.put("HARD", 0L);
		for (Object[] row : submissionRepository.findDifficultyBreakdownByUserId(userId)) {
			String key = String.valueOf(row[0]).toUpperCase(Locale.ROOT);
			diffCounts.put(key, ((Number) row[1]).longValue());
		}
		List<BreakdownItemDTO> difficulties = List.of(
				new BreakdownItemDTO("Easy", diffCounts.get("EASY"), DIFFICULTY_COLORS.get("EASY")),
				new BreakdownItemDTO("Medium", diffCounts.get("MEDIUM"), DIFFICULTY_COLORS.get("MEDIUM")),
				new BreakdownItemDTO("Hard", diffCounts.get("HARD"), DIFFICULTY_COLORS.get("HARD")));

		String solvedBreakdown = String.format("%d Easy · %d Medium · %d Hard",
				diffCounts.get("EASY"), diffCounts.get("MEDIUM"), diffCounts.get("HARD"));

		List<TagCountDTO> mostSolvedTags = submissionRepository.findTopSolvedTagsByUserId(userId, TOP_TAGS_LIMIT)
				.stream()
				.map(row -> new TagCountDTO((String) row[0], ((Number) row[1]).longValue()))
				.toList();

		List<UserAchievementDTO> achievements = achievementRepository.findByUserId(userId).stream()
				.map(view -> new UserAchievementDTO(
						view.getId(),
						view.getName(),
						view.getContent(),
						view.getContest(),
						view.getAwardedAt(),
						view.getImage()))
				.toList();

		OverviewStatsDTO stats = new OverviewStatsDTO(
				solvedPuzzles,
				solvedBreakdown,
				contestsEntered,
				acceptedRuns,
				totalRuns,
				acceptanceRate,
				streaks[0],
				streaks[1]);

		return new UserProfileOverviewDTO(
				stats,
				availableYears,
				heatmap,
				recentPuzzles,
				languages,
				difficulties,
				mostSolvedTags,
				achievements);
	}

	@Transactional(readOnly = true)
	public UserSolvedPuzzlePageDTO getSolvedPuzzles(
			Integer userId,
			String query,
			String difficulty,
			int page,
			int size) {
		requireUserExists(userId);
		validatePagination(page, size);

		String normalizedQuery = StringUtils.hasText(query) ? query.trim() : "";
		String normalizedDifficulty = parseDifficulty(difficulty);
		int offset = page * size;

		long totalCount = submissionRepository.countSolvedPuzzlesFiltered(
				userId, normalizedQuery, normalizedDifficulty);
		List<Integer> puzzleIds = submissionRepository.findSolvedPuzzleIdsFiltered(
				userId, normalizedQuery, normalizedDifficulty, size, offset);
		List<PuzzleDTO> puzzles = loadPuzzlesInOrder(puzzleIds);
		boolean hasMore = offset + puzzles.size() < totalCount;
		return new UserSolvedPuzzlePageDTO(puzzles, totalCount, hasMore);
	}

	@Transactional(readOnly = true)
	public UserContestPageDTO getContests(Integer userId, String query, int page, int size) {
		requireUserExists(userId);
		validatePagination(page, size);

		String normalizedQuery = StringUtils.hasText(query) ? query.trim() : "";
		int offset = page * size;

		long totalCount = userContestRepository.countContestsByUserId(userId, normalizedQuery);
		List<Integer> contestIds = userContestRepository.findContestIdsByUserId(
				userId, normalizedQuery, size, offset);
		List<ContestDTO> contests = loadContestsInOrder(contestIds);
		boolean hasMore = offset + contests.size() < totalCount;
		return new UserContestPageDTO(contests, totalCount, hasMore);
	}

	@Transactional
	public UserProfileDTO updateMyProfile(AuthenticatedFirebaseUser firebaseUser, UpdateProfileRequest request) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		String name = request.name() == null ? "" : request.name().trim();
		if (name.isEmpty()) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}

		String bio = request.bio() == null ? user.getBio() : request.bio();
		String imageUrl = resolveImageUrl(request.imageUrl(), user.getImageUrl(),
				ImageUploadService.userAvatarFolder(user.getId()));
		String bannerUrl = resolveImageUrl(request.bannerUrl(), user.getBannerUrl(),
				ImageUploadService.userBannerFolder(user.getId()));

		user.setName(name);
		user.setBio(bio);
		user.setImageUrl(imageUrl);
		user.setBannerUrl(bannerUrl);
		// Flush ngay để vi phạm UNIQUE của user_name được dịch thành 409 qua GlobalExceptionHandler.
		return toProfileDTO(userRepository.saveAndFlush(user));
	}

	private User findUserOrThrow(Integer userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new ApiException(ErrorCode.PROFILE_NOT_FOUND));
	}

	private void validatePagination(int page, int size) {
		if (page < 0 || !ALLOWED_PAGE_SIZES.contains(size)) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
	}

	private String parseDifficulty(String raw) {
		if (!StringUtils.hasText(raw)) {
			return "";
		}
		try {
			return PuzzleDifficulty.valueOf(raw.trim().toUpperCase(Locale.ROOT)).name();
		} catch (IllegalArgumentException exception) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
	}

	private List<PuzzleDTO> loadPuzzlesInOrder(List<Integer> puzzleIds) {
		if (puzzleIds.isEmpty()) {
			return List.of();
		}
		Map<Integer, Puzzle> byId = puzzleRepository.findAllById(puzzleIds).stream()
				.collect(Collectors.toMap(Puzzle::getId, Function.identity()));
		List<Puzzle> ordered = new ArrayList<>(puzzleIds.size());
		for (Integer id : puzzleIds) {
			Puzzle puzzle = byId.get(id);
			if (puzzle != null) {
				ordered.add(puzzle);
			}
		}
		return puzzleService.toDTOs(ordered);
	}

	private List<ContestDTO> loadContestsInOrder(List<Integer> contestIds) {
		if (contestIds.isEmpty()) {
			return List.of();
		}
		Map<Integer, Contest> byId = contestRepository.findAllById(contestIds).stream()
				.collect(Collectors.toMap(Contest::getId, Function.identity()));
		List<Contest> ordered = new ArrayList<>(contestIds.size());
		for (Integer id : contestIds) {
			Contest contest = byId.get(id);
			if (contest != null) {
				ordered.add(contest);
			}
		}
		return contestService.enrichContests(ordered);
	}

	// Tính [currentStreak, longestStreak] từ danh sách ngày (UTC) đã sắp xếp giảm dần.
	private int[] computeStreaks(List<LocalDate> descDates) {
		if (descDates.isEmpty()) {
			return new int[] { 0, 0 };
		}

		LocalDate today = LocalDate.now(ZoneOffset.UTC);
		int currentStreak = 0;
		LocalDate latest = descDates.get(0);
		if (latest.equals(today) || latest.equals(today.minusDays(1))) {
			currentStreak = 1;
			for (int i = 1; i < descDates.size(); i++) {
				if (descDates.get(i).equals(descDates.get(i - 1).minusDays(1))) {
					currentStreak++;
				} else {
					break;
				}
			}
		}

		int longestStreak = 1;
		int run = 1;
		for (int i = 1; i < descDates.size(); i++) {
			if (descDates.get(i).equals(descDates.get(i - 1).minusDays(1))) {
				run++;
				longestStreak = Math.max(longestStreak, run);
			} else {
				run = 1;
			}
		}

		return new int[] { currentStreak, longestStreak };
	}

	// null giữ nguyên ảnh hiện tại; chuỗi rỗng "" xóa ảnh; URL mới phải thuộc thư mục của user.
	private String resolveImageUrl(String requestedUrl, String currentUrl, String folder) {
		if (requestedUrl == null) {
			return currentUrl;
		}
		if (requestedUrl.isBlank()) {
			return null;
		}
		if (requestedUrl.equals(currentUrl)) {
			return currentUrl;
		}
		return imageUploadService.requireOwnedUrl(requestedUrl, folder);
	}

	private UserProfileDTO toProfileDTO(User user) {
		return toProfileDTO(user, false);
	}

	private UserProfileDTO toProfileDTO(User user, boolean following) {
		int followingCount = Math.toIntExact(followRepository.countByIdFollowerId(user.getId()));
		int followersCount = Math.toIntExact(followRepository.countByIdFolloweeId(user.getId()));
		return UserProfileDTO.from(user, followingCount, followersCount, following);
	}

	private FollowStatusDTO buildFollowStatus(Integer userId, boolean following) {
		int followingCount = Math.toIntExact(followRepository.countByIdFollowerId(userId));
		int followersCount = Math.toIntExact(followRepository.countByIdFolloweeId(userId));
		return new FollowStatusDTO(following, followingCount, followersCount);
	}
}
