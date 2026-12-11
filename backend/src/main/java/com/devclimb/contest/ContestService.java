package com.devclimb.contest;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.achievement.Achievement;
import com.devclimb.achievement.AchievementAwardService;
import com.devclimb.achievement.AchievementDTO;
import com.devclimb.achievement.AchievementRepository;
import com.devclimb.achievement.ContestAchievementRequest;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.notification.NotificationEvent;
import com.devclimb.notification.NotificationKind;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.util.LikePattern;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.language.PuzzleLanguage;
import com.devclimb.language.PuzzleLanguageDTO;
import com.devclimb.language.PuzzleLanguageRepository;
import com.devclimb.ptag.PtagPuzzleRepository;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.upload.ImageUploadService;
import com.devclimb.user.User;

// Service xử lý nghiệp vụ và giao dịch cơ sở dữ liệu cho cuộc thi
@Service
public class ContestService {

	private final ContestRepository contestRepository;
	private final PuzzleContestRepository puzzleContestRepository;
	private final UserContestRepository userContestRepository;
	private final AchievementRepository achievementRepository;
	private final AchievementAwardService achievementAwardService;
	private final AuthenticationService authenticationService;
	private final PuzzleLanguageRepository puzzleLanguageRepository;
	private final PtagPuzzleRepository ptagPuzzleRepository;
	private final SubmissionRepository submissionRepository;
	private final CommunityRepository communityRepository;
	private final CommunityAccessService communityAccessService;
	private final ImageUploadService imageUploadService;
	private final NotificationPublisher notificationPublisher;

	public ContestService(
			ContestRepository contestRepository,
			PuzzleContestRepository puzzleContestRepository,
			UserContestRepository userContestRepository,
			AchievementRepository achievementRepository,
			AchievementAwardService achievementAwardService,
			AuthenticationService authenticationService,
			PuzzleLanguageRepository puzzleLanguageRepository,
			PtagPuzzleRepository ptagPuzzleRepository,
			SubmissionRepository submissionRepository,
			CommunityRepository communityRepository,
			CommunityAccessService communityAccessService,
			ImageUploadService imageUploadService,
			NotificationPublisher notificationPublisher) {
		this.notificationPublisher = notificationPublisher;
		this.contestRepository = contestRepository;
		this.puzzleContestRepository = puzzleContestRepository;
		this.userContestRepository = userContestRepository;
		this.achievementRepository = achievementRepository;
		this.achievementAwardService = achievementAwardService;
		this.authenticationService = authenticationService;
		this.puzzleLanguageRepository = puzzleLanguageRepository;
		this.ptagPuzzleRepository = ptagPuzzleRepository;
		this.submissionRepository = submissionRepository;
		this.communityRepository = communityRepository;
		this.communityAccessService = communityAccessService;
		this.imageUploadService = imageUploadService;
	}

	private static final int MAX_PAGE_SIZE = 20;

	@Transactional(readOnly = true)
	public ContestPageDTO listContests(Integer communityId, int page, int size) {
		return listContests(communityId, null, page, size);
	}

	@Transactional(readOnly = true)
	public ContestPageDTO listContests(Integer communityId, String query, int page, int size) {
		int safePage = Math.max(0, page);
		int safeSize = Math.min(Math.max(1, size), MAX_PAGE_SIZE);
		PageRequest pageable = PageRequest.of(safePage, safeSize);
		String pattern = LikePattern.containing(query);
		Slice<Contest> slice;
		if (pattern != null) {
			// Tìm theo tên đi qua trang /contests nên không kết hợp với lọc theo cộng đồng.
			slice = contestRepository.findPageByTitleOrdered(pattern, pageable);
		} else if (communityId != null) {
			slice = contestRepository.findPageByCommunityIdOrdered(communityId, pageable);
		} else {
			slice = contestRepository.findPageOrdered(pageable);
		}
		return new ContestPageDTO(enrichContests(slice.getContent()), slice.hasNext());
	}

	public List<ContestDTO> enrichContests(List<Contest> contests) {
		if (contests.isEmpty()) {
			return List.of();
		}

		List<Integer> contestIds = contests.stream().map(Contest::getId).toList();
		Map<Integer, Long> registeredCounts = userContestRepository.countByContestIds(contestIds).stream()
				.collect(Collectors.toMap(row -> (Integer) row[0], row -> (Long) row[1]));
		Map<Integer, Long> puzzleCounts = puzzleContestRepository.countByContestIds(contestIds).stream()
				.collect(Collectors.toMap(row -> (Integer) row[0], row -> (Long) row[1]));
		Map<Integer, AchievementDTO> achievements = new HashMap<>();
		for (Achievement achievement : achievementRepository.findByContestIdInOrderByIdAsc(contestIds)) {
			achievements.putIfAbsent(achievement.getContestId(), AchievementDTO.from(achievement));
		}

		return contests.stream()
				.map(contest -> ContestDTO.from(
						contest,
						registeredCounts.getOrDefault(contest.getId(), 0L),
						puzzleCounts.getOrDefault(contest.getId(), 0L),
						achievements.get(contest.getId())))
				.toList();
	}

	@Transactional(readOnly = true)
	public ContestDTO getContest(Integer id) {
		return getContest(id, null);
	}

	@Transactional(readOnly = true)
	public ContestDTO getContest(Integer id, AuthenticatedFirebaseUser firebaseUser) {
		Contest contest = contestRepository.findByIdWithCommunity(id)
				.orElseThrow(() -> new ApiException(ErrorCode.CONTEST_NOT_FOUND));
		long registeredCount = userContestRepository.countByIdContestId(contest.getId());
		long puzzleCount = puzzleContestRepository.countByIdContestId(contest.getId());
		Achievement achievementEntity = achievementRepository.findFirstByContestIdOrderByIdAsc(contest.getId())
				.orElse(null);
		AchievementDTO achievement = null;
		if (achievementEntity != null) {
			boolean earned = false;
			if (firebaseUser != null) {
				try {
					User user = authenticationService.findCurrentUser(firebaseUser);
					if (user != null) {
						earned = achievementRepository.existsUserAchievement(user.getId(), achievementEntity.getId());
					}
				} catch (Exception ex) {
					// Không để lỗi xác thực làm sập endpoint lấy chi tiết cuộc thi
					earned = false;
				}
			}
			achievement = AchievementDTO.from(achievementEntity, earned);
		}
		return ContestDTO.from(contest, registeredCount, puzzleCount, achievement);
	}

	// Tạo cuộc thi mới thuộc về một cộng đồng
	@Transactional
	public ContestDTO createContest(CreateContestRequest request, AuthenticatedFirebaseUser firebaseUser) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Community community = communityRepository.findById(request.communityId())
				.filter(Community::isActive)
				.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
		communityAccessService.requirePermission(user.getId(), community.getId(), CommunityPermission.RUN_CONTESTS);
		validateContestSchedule(request.startTime(), request.endTime());

		Contest contest = new Contest(
				community,
				request.title().trim(),
				request.content().trim(),
				normalizeBanner(request.banner()),
				request.startTime(),
				request.endTime());
		contestRepository.saveAndFlush(contest);
		notificationPublisher.publish(NotificationEvent.toSubscribers(NotificationKind.NEW_CONTEST, user.getId(),
				List.of(), community.getId(), null, null, contest.getId()));
		return ContestDTO.from(contest, 0L, 0L);
	}

	// Cập nhật thông tin cuộc thi ở chế độ chỉnh sửa
	@Transactional
	public ContestDTO updateContest(Integer id, UpdateContestRequest request, AuthenticatedFirebaseUser firebaseUser) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Contest contest = contestRepository.findByIdWithCommunity(id)
				.orElseThrow(() -> new ApiException(ErrorCode.CONTEST_NOT_FOUND));
		communityAccessService.requirePermission(user.getId(), contest.getCommunity().getId(), CommunityPermission.RUN_CONTESTS);
		validateContestSchedule(request.startTime(), request.endTime());

		contest.setTitle(request.title().trim());
		contest.setContent(request.content().trim());
		contest.setBanner(normalizeBanner(request.banner()));
		contest.setStartTime(request.startTime());
		contest.setEndTime(request.endTime());
		contestRepository.saveAndFlush(contest);

		AchievementDTO achievement = upsertAchievement(contest.getId(), user.getId(), request.achievement());
		long registeredCount = userContestRepository.countByIdContestId(contest.getId());
		long puzzleCount = puzzleContestRepository.countByIdContestId(contest.getId());
		return ContestDTO.from(contest, registeredCount, puzzleCount, achievement);
	}

	// Xóa cuộc thi và toàn bộ thành tích gắn với cuộc thi đó
	@Transactional
	public void deleteContest(Integer id, AuthenticatedFirebaseUser firebaseUser) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Contest contest = contestRepository.findByIdWithCommunity(id)
				.orElseThrow(() -> new ApiException(ErrorCode.CONTEST_NOT_FOUND));
		communityAccessService.requirePermission(user.getId(), contest.getCommunity().getId(), CommunityPermission.RUN_CONTESTS);

		achievementRepository.deleteByContestId(contest.getId());
		contestRepository.delete(contest);
	}

	private AchievementDTO upsertAchievement(
			Integer contestId,
			Integer userId,
			ContestAchievementRequest request) {
		Achievement existing = achievementRepository.findFirstByContestIdOrderByIdAsc(contestId).orElse(null);
		if (request == null) {
			return existing != null ? AchievementDTO.from(existing) : null;
		}

		String name = request.name() == null ? "" : request.name().trim();
		String content = request.content() == null ? "" : request.content().trim();
		String rawImage = request.image() == null ? "" : request.image().trim();

		if (name.isEmpty() && content.isEmpty() && rawImage.isEmpty()) {
			return existing != null ? AchievementDTO.from(existing) : null;
		}
		if (name.isEmpty() || content.isEmpty()) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}

		String resolvedImage = resolveAchievementImage(rawImage, existing != null ? existing.getImage() : null, userId);
		Achievement target = existing != null
				? existing
				: new Achievement(contestId, name, content, resolvedImage);
		target.setName(name);
		target.setContent(content);
		target.setImage(resolvedImage);
		return AchievementDTO.from(achievementRepository.saveAndFlush(target));
	}

	private String resolveAchievementImage(String requestedUrl, String currentUrl, Integer userId) {
		if (requestedUrl.isEmpty()) {
			return null;
		}
		if (requestedUrl.equals(currentUrl)) {
			return currentUrl;
		}
		return imageUploadService.requireOwnedUrl(requestedUrl, ImageUploadService.achievementImageFolder(userId));
	}

	// Đăng ký tham gia cuộc thi
	@Transactional
	public ContestantDTO joinContest(Integer id, AuthenticatedFirebaseUser firebaseUser) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Contest contest = contestRepository.findById(id)
				.orElseThrow(() -> new ApiException(ErrorCode.CONTEST_NOT_FOUND));

		if (Instant.now().isAfter(contest.getEndTime())) {
			throw new ApiException(ErrorCode.CONTEST_ENDED);
		}

		if (!userContestRepository.existsByIdUserIdAndIdContestId(user.getId(), id)) {
			userContestRepository.saveAndFlush(new UserContest(user, contest));
		}

		achievementAwardService.awardIfEligible(user.getId(), id);
		long points = userContestRepository.calculateUserContestPoints(user.getId(), id);
		return new ContestantDTO(user.getId(), user.getName(), user.getImageUrl(), user.isAdmin(), points);
	}

	// Lấy danh sách thí sinh và bảng xếp hạng điểm số của cuộc thi
	@Transactional(readOnly = true)
	public List<ContestantDTO> listContestants(Integer id) {
		if (!contestRepository.existsById(id)) {
			throw new ApiException(ErrorCode.CONTEST_NOT_FOUND);
		}

		return userContestRepository.findContestantsByContestId(id).stream()
				.map(row -> new ContestantDTO(
						row.getUserId(),
						row.getUserName(),
						row.getUserImage(),
						Boolean.TRUE.equals(row.getIsAdmin()),
						row.getPoints() != null ? row.getPoints() : 0L))
				.toList();
	}

	// Lấy danh sách bài toán thuộc cuộc thi kèm số điểm tương ứng và trạng thái đã giải của người dùng
	@Transactional(readOnly = true)
	public List<ContestPuzzleDTO> listContestPuzzles(Integer id, AuthenticatedFirebaseUser firebaseUser) {
		if (!contestRepository.existsById(id)) {
			throw new ApiException(ErrorCode.CONTEST_NOT_FOUND);
		}

		List<PuzzleContest> puzzleContests = puzzleContestRepository.findByContestIdWithPuzzle(id);
		if (puzzleContests.isEmpty()) {
			return List.of();
		}

		List<Integer> puzzleIds = puzzleContests.stream()
				.map(pc -> pc.getPuzzle().getId())
				.toList();

		Map<Integer, List<PuzzleLanguageDTO>> languagesByPuzzle = new HashMap<>();
		for (PuzzleLanguage puzzleLanguage : puzzleLanguageRepository
				.findByPuzzle_IdInOrderByPuzzle_IdAscLanguage_IdAsc(puzzleIds)) {
			languagesByPuzzle.computeIfAbsent(puzzleLanguage.getPuzzle().getId(), key -> new ArrayList<>())
					.add(PuzzleLanguageDTO.from(puzzleLanguage));
		}

		Map<Integer, List<String>> tagsByPuzzle = new HashMap<>();
		for (Object[] row : ptagPuzzleRepository.findTagNamesByPuzzleIds(puzzleIds)) {
			tagsByPuzzle.computeIfAbsent((Integer) row[0], key -> new ArrayList<>())
					.add((String) row[1]);
		}

		Set<Integer> solvedPuzzleIds = Set.of();
		if (firebaseUser != null && !puzzleIds.isEmpty()) {
			try {
				User user = authenticationService.findCurrentUser(firebaseUser);
				if (user != null) {
					solvedPuzzleIds = submissionRepository.findSolvedPuzzleIds(user.getId(), puzzleIds);
				}
			} catch (Exception ex) {
				// Không để lỗi xác thực làm sập endpoint lấy danh sách bài toán
				solvedPuzzleIds = Set.of();
			}
		}

		final Set<Integer> finalSolvedPuzzleIds = solvedPuzzleIds;
		return puzzleContests.stream()
				.map(pc -> {
					Integer puzzleId = pc.getPuzzle().getId();
					boolean solved = finalSolvedPuzzleIds.contains(puzzleId);
					return ContestPuzzleDTO.from(
							pc,
							languagesByPuzzle.getOrDefault(puzzleId, List.of()),
							tagsByPuzzle.getOrDefault(puzzleId, List.of()),
							solved);
				})
				.toList();
	}

	private void validateContestSchedule(Instant startTime, Instant endTime) {
		if (!endTime.isAfter(startTime)) {
			throw new ApiException(ErrorCode.CONTEST_SCHEDULE_INVALID);
		}
	}

	private String normalizeBanner(String banner) {
		return imageUploadService.requireOwnedUrl(banner == null ? null : banner.trim(), ImageUploadService.CONTEST_IMAGE_FOLDER);
	}
}
