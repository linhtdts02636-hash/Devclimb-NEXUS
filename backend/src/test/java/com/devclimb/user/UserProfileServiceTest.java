package com.devclimb.user;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.achievement.AchievementRepository;
import com.devclimb.achievement.UserAchievementView;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.Community;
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
import com.devclimb.support.TestData;
import com.devclimb.upload.ImageUploadService;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
class UserProfileServiceTest {

	@Mock
	private UserRepository userRepository;
	@Mock
	private FollowRepository followRepository;
	@Mock
	private SubmissionRepository submissionRepository;
	@Mock
	private PuzzleRepository puzzleRepository;
	@Mock
	private PuzzleService puzzleService;
	@Mock
	private UserContestRepository userContestRepository;
	@Mock
	private ContestRepository contestRepository;
	@Mock
	private ContestService contestService;
	@Mock
	private AchievementRepository achievementRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private ImageUploadService imageUploadService;

	@InjectMocks
	private UserProfileService userProfileService;

	@Test
	void getProfile_returnsProfileOrThrowsProfileNotFound() {
		User target = user(8);
		when(userRepository.findById(8)).thenReturn(Optional.of(target));

		UserProfileDTO dto = userProfileService.getProfile(8);
		assertThat(dto.id()).isEqualTo(8);
		assertThat(dto.name()).isEqualTo("user8");

		when(userRepository.findById(99)).thenReturn(Optional.empty());
		assertErrorCode(() -> userProfileService.getProfile(99), ErrorCode.PROFILE_NOT_FOUND);
	}

	@Test
	void updateMyProfile_rejectsBlankNameAndKeepsUnchangedExternalAvatar() {
		User current = user(8);
		current.setImageUrl("https://lh3.googleusercontent.com/old-avatar");
		when(authenticationService.findCurrentUser(any())).thenReturn(current);

		assertErrorCode(
				() -> userProfileService.updateMyProfile(firebaseUser(), new UpdateProfileRequest("   ", "bio", null, null)),
				ErrorCode.INVALID_REQUEST);

		when(userRepository.saveAndFlush(current)).thenReturn(current);
		when(imageUploadService.requireOwnedUrl("https://cdn.example.com/users/banners/8/b.png", "users/banners/8/"))
				.thenReturn("https://cdn.example.com/users/banners/8/b.png");

		UserProfileDTO updated = userProfileService.updateMyProfile(firebaseUser(), new UpdateProfileRequest(
				"  New Name ",
				"Hello",
				"https://lh3.googleusercontent.com/old-avatar",
				"https://cdn.example.com/users/banners/8/b.png"));

		assertThat(updated.name()).isEqualTo("New Name");
		assertThat(updated.bio()).isEqualTo("Hello");
		assertThat(updated.imageUrl()).isEqualTo("https://lh3.googleusercontent.com/old-avatar");
		assertThat(updated.bannerUrl()).isEqualTo("https://cdn.example.com/users/banners/8/b.png");
		// Ảnh Google cũ không đổi thì không kiểm tra prefix R2.
		verify(imageUploadService, never()).requireOwnedUrl("https://lh3.googleusercontent.com/old-avatar",
				"users/avatars/8/");
	}

	@Test
	void updateMyProfile_clearsBannerWhenBlankStringSentAndPreservesOnNull() {
		User current = user(8);
		current.setBannerUrl("https://cdn.example.com/users/banners/8/old.png");
		when(authenticationService.findCurrentUser(any())).thenReturn(current);
		when(userRepository.saveAndFlush(current)).thenReturn(current);

		UserProfileDTO kept = userProfileService.updateMyProfile(firebaseUser(),
				new UpdateProfileRequest("Name", "bio", null, null));
		assertThat(kept.bannerUrl()).isEqualTo("https://cdn.example.com/users/banners/8/old.png");

		UserProfileDTO cleared = userProfileService.updateMyProfile(firebaseUser(),
				new UpdateProfileRequest("Name", "bio", null, ""));
		assertThat(cleared.bannerUrl()).isNull();
	}

	@Test
	void getProfile_withViewerResolvesFollowingAndFallsBackOnAuthError() {
		// Lỗi xác thực khi đọc người xem không được làm sập endpoint xem hồ sơ công khai.
		User target = user(8);
		User viewer = user(3);
		when(userRepository.findById(8)).thenReturn(Optional.of(target));
		when(authenticationService.findCurrentUser(any())).thenReturn(viewer);
		when(followRepository.existsByIdFollowerIdAndIdFolloweeId(3, 8)).thenReturn(true);

		UserProfileDTO dto = userProfileService.getProfile(8, firebaseUser());
		assertThat(dto.following()).isTrue();

		when(authenticationService.findCurrentUser(any())).thenThrow(new RuntimeException("auth fail"));
		UserProfileDTO fallback = userProfileService.getProfile(8, firebaseUser());
		assertThat(fallback.following()).isFalse();
	}

	@Test
	void getOverview_computesStatsStreaksBreakdownsAndAchievements() {
		// Tổng hợp tỷ lệ accepted, chuỗi ngày liên tiếp, bảng màu ngôn ngữ (kèm màu mặc định) và thành tựu.
		when(userRepository.existsById(8)).thenReturn(true);
		when(submissionRepository.countTotalByUserId(8)).thenReturn(4L);
		when(submissionRepository.countAcceptedByUserId(8)).thenReturn(3L);
		when(submissionRepository.countDistinctSolvedPuzzlesByUserId(8)).thenReturn(2L);
		when(userContestRepository.countByIdUserId(8)).thenReturn(1L);

		LocalDate today = LocalDate.now(ZoneOffset.UTC);
		when(submissionRepository.findDistinctSubmissionDates(8)).thenReturn(List.of(
				today.toString(),
				today.minusDays(1).toString(),
				today.minusDays(4).toString()));
		when(submissionRepository.findDistinctSubmissionYears(8)).thenReturn(List.of(today.getYear() - 1));
		when(submissionRepository.findHeatmapByUserIdAndYear(8, today.getYear()))
				.thenReturn(List.<Object[]>of(new Object[] { today.toString(), 2L }));

		User author = user(1);
		Community comm = TestData.community(10, "algo", true, 3);
		Puzzle p1 = new Puzzle(author, comm, PuzzleDifficulty.EASY, "A", "c");
		ReflectionTestUtils.setField(p1, "id", 101);
		when(submissionRepository.findRecentSolvedPuzzleIds(8, 6)).thenReturn(List.of(101));
		when(puzzleRepository.findAllById(List.of(101))).thenReturn(List.of(p1));
		when(puzzleService.toDTOs(List.of(p1))).thenReturn(List.of(PuzzleDTO.from(p1)));

		when(submissionRepository.findLanguageBreakdownByUserId(8))
				.thenReturn(List.<Object[]>of(new Object[] { "Python", 2L }, new Object[] { "Rust", 1L }));
		when(submissionRepository.findDifficultyBreakdownByUserId(8))
				.thenReturn(List.<Object[]>of(new Object[] { "EASY", 1L }, new Object[] { "HARD", 1L }));
		when(submissionRepository.findTopSolvedTagsByUserId(8, 15))
				.thenReturn(List.<Object[]>of(new Object[] { "dp", 2L }));

		UserAchievementView ach = new UserAchievementView() {
			public Integer getId() { return 1; }
			public String getName() { return "First Solve"; }
			public String getContent() { return "Solved first puzzle"; }
			public String getContest() { return "Round 1"; }
			public Instant getAwardedAt() { return Instant.EPOCH; }
			public String getImage() { return null; }
		};
		when(achievementRepository.findByUserId(8)).thenReturn(List.of(ach));

		UserProfileOverviewDTO overview = userProfileService.getOverview(8, null);

		assertThat(overview.stats().acceptanceRate()).isEqualTo("75.0%");
		assertThat(overview.stats().streakDays()).isEqualTo(2);
		assertThat(overview.stats().longestStreakDays()).isEqualTo(2);
		assertThat(overview.stats().solvedBreakdown()).isEqualTo("1 Easy · 0 Medium · 1 Hard");
		assertThat(overview.availableYears()).containsExactly(today.getYear(), today.getYear() - 1);
		assertThat(overview.heatmap()).hasSize(1);
		assertThat(overview.recentPuzzles()).hasSize(1);
		assertThat(overview.languages()).extracting(UserProfileOverviewDTO.BreakdownItemDTO::color)
				.containsExactly("#4ad08a", "#6f93ff");
		assertThat(overview.mostSolvedTags()).hasSize(1);
		assertThat(overview.achievements()).hasSize(1);
	}

	@Test
	void getSolvedPuzzles_and_getContests_validatePaginationDifficultyAndReturnPages() {
		// Kiểm tra chặn page âm, size ngoài {10,30,50}, độ khó không hợp lệ và tính toán cờ hasMore.
		when(userRepository.existsById(8)).thenReturn(true);
		assertErrorCode(() -> userProfileService.getSolvedPuzzles(8, "", null, -1, 10), ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> userProfileService.getSolvedPuzzles(8, "", null, 0, 20), ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> userProfileService.getSolvedPuzzles(8, "", "invalid", 0, 10), ErrorCode.INVALID_REQUEST);

		User author = user(1);
		Community comm = TestData.community(10, "algo", true, 3);
		Puzzle p1 = new Puzzle(author, comm, PuzzleDifficulty.EASY, "A", "c");
		ReflectionTestUtils.setField(p1, "id", 101);
		when(submissionRepository.countSolvedPuzzlesFiltered(8, "two", "EASY")).thenReturn(15L);
		when(submissionRepository.findSolvedPuzzleIdsFiltered(8, "two", "EASY", 10, 0)).thenReturn(List.of(101));
		when(puzzleRepository.findAllById(List.of(101))).thenReturn(List.of(p1));
		when(puzzleService.toDTOs(List.of(p1))).thenReturn(List.of(PuzzleDTO.from(p1)));

		UserSolvedPuzzlePageDTO puzzlePage = userProfileService.getSolvedPuzzles(8, " two ", "easy", 0, 10);
		assertThat(puzzlePage.totalCount()).isEqualTo(15L);
		assertThat(puzzlePage.hasMore()).isTrue();
		assertThat(puzzlePage.puzzles()).hasSize(1);

		Contest c1 = new Contest(comm, "Round 1", "desc", null, Instant.EPOCH, Instant.EPOCH.plusSeconds(3600));
		ReflectionTestUtils.setField(c1, "id", 55);
		when(userContestRepository.countContestsByUserId(8, "")).thenReturn(1L);
		when(userContestRepository.findContestIdsByUserId(8, "", 10, 0)).thenReturn(List.of(55));
		when(contestRepository.findAllById(List.of(55))).thenReturn(List.of(c1));
		when(contestService.enrichContests(List.of(c1))).thenReturn(List.of(
				new ContestDTO(55, "Round 1", "desc", null, Instant.EPOCH, Instant.EPOCH.plusSeconds(3600), 10, "algo", null, 1L, 1L, "ENDED", null)));

		UserContestPageDTO contestPage = userProfileService.getContests(8, null, 0, 10);
		assertThat(contestPage.totalCount()).isEqualTo(1L);
		assertThat(contestPage.hasMore()).isFalse();
		assertThat(contestPage.contests()).hasSize(1);
	}
}
