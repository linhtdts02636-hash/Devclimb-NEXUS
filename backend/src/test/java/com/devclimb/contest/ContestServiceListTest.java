package com.devclimb.contest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.SliceImpl;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.achievement.Achievement;
import com.devclimb.achievement.AchievementAwardService;
import com.devclimb.achievement.AchievementRepository;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.language.PuzzleLanguageRepository;
import com.devclimb.ptag.PtagPuzzleRepository;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.upload.ImageUploadService;
import com.devclimb.user.User;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của cuộc thi dịch vụ danh sách bằng JUnit 5 và Mockito.
class ContestServiceListTest {

	@Mock
	private ContestRepository contestRepository;
	@Mock
	private PuzzleContestRepository puzzleContestRepository;
	@Mock
	private UserContestRepository userContestRepository;
	@Mock
	private AchievementRepository achievementRepository;
	@Mock
	private AchievementAwardService achievementAwardService;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private PuzzleLanguageRepository puzzleLanguageRepository;
	@Mock
	private PtagPuzzleRepository ptagPuzzleRepository;
	@Mock
	private SubmissionRepository submissionRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private CommunityAccessService communityAccessService;
	@Mock
	private ImageUploadService imageUploadService;

	private ContestService contestService;

	@BeforeEach
	void setUp() {
		contestService = new ContestService(
				contestRepository,
				puzzleContestRepository,
				userContestRepository,
				achievementRepository,
				achievementAwardService,
				authenticationService,
				puzzleLanguageRepository,
				ptagPuzzleRepository,
				submissionRepository,
				communityRepository,
				communityAccessService,
				imageUploadService,
				org.mockito.Mockito.mock(com.devclimb.notification.NotificationPublisher.class));
	}

	// Tình huống: danh sách contests clamps trang và kích thước và enriches counts. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listContests_clampsPageAndSize_andEnrichesCounts() {
		Community community = new Community("algo-club", "shoutout", true, "", "");
		ReflectionTestUtils.setField(community, "id", 10);
		Contest contest = new Contest(community, "Round 1", "Body", "", Instant.now(), Instant.now().plusSeconds(3600));
		ReflectionTestUtils.setField(contest, "id", 55);

		PageRequest expectedPageable = PageRequest.of(0, 20);
		when(contestRepository.findPageOrdered(expectedPageable))
				.thenReturn(new SliceImpl<>(List.of(contest), expectedPageable, true));
		when(userContestRepository.countByContestIds(List.of(55)))
				.thenReturn(List.<Object[]>of(new Object[] { 55, 14L }));
		when(puzzleContestRepository.countByContestIds(List.of(55)))
				.thenReturn(List.<Object[]>of(new Object[] { 55, 4L }));

		ContestPageDTO result = contestService.listContests(null, -2, 99);

		verify(contestRepository).findPageOrdered(expectedPageable);
		assertThat(result.hasMore()).isTrue();
		assertThat(result.contests()).hasSize(1);
		assertThat(result.contests().get(0).registeredCount()).isEqualTo(14L);
		assertThat(result.contests().get(0).puzzleCount()).isEqualTo(4L);
	}

	// Tình huống: danh sách contests lọc bằng mã cộng đồng khi provided. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listContests_filtersByCommunityId_whenProvided() {
		when(contestRepository.findPageByCommunityIdOrdered(eq(10), any(PageRequest.class)))
				.thenReturn(new SliceImpl<>(List.of(), PageRequest.of(1, 6), false));

		ContestPageDTO result = contestService.listContests(10, 1, 6);

		verify(contestRepository).findPageByCommunityIdOrdered(10, PageRequest.of(1, 6));
		assertThat(result.contests()).isEmpty();
		assertThat(result.hasMore()).isFalse();
	}

	// Tình huống: danh sách contests searches bằng escaped title khi truy vấn given. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listContests_searchesByEscapedTitle_whenQueryGiven() {
		PageRequest expectedPageable = PageRequest.of(0, 6);
		when(contestRepository.findPageByTitleOrdered("%round\\_1%", expectedPageable))
				.thenReturn(new SliceImpl<>(List.of(), expectedPageable, false));

		ContestPageDTO result = contestService.listContests(null, "  Round_1 ", 0, 6);

		verify(contestRepository).findPageByTitleOrdered("%round\\_1%", expectedPageable);
		assertThat(result.contests()).isEmpty();
	}

	// Tình huống: lấy cuộc thi đánh dấu thành tích earned khi người dùng có earned it. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void getContest_marksAchievementEarned_whenUserHasEarnedIt() {
		Community community = new Community("algo-club", "shoutout", true, "", "");
		ReflectionTestUtils.setField(community, "id", 10);
		Contest contest = new Contest(community, "Round 1", "Body", "", Instant.now(), Instant.now().plusSeconds(3600));
		ReflectionTestUtils.setField(contest, "id", 55);
		Achievement achievement = new Achievement(55, "Champion", "Max score", null);
		ReflectionTestUtils.setField(achievement, "id", 88);
		AuthenticatedFirebaseUser firebaseUser = new AuthenticatedFirebaseUser("uid-1", "a@b.com", "alice", null, true, "password");
		User user = new User("a@b.com", "alice", "uid-1", null);
		ReflectionTestUtils.setField(user, "id", 7);

		when(contestRepository.findByIdWithCommunity(55)).thenReturn(Optional.of(contest));
		when(userContestRepository.countByIdContestId(55)).thenReturn(3L);
		when(puzzleContestRepository.countByIdContestId(55)).thenReturn(2L);
		when(achievementRepository.findFirstByContestIdOrderByIdAsc(55)).thenReturn(Optional.of(achievement));
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(user);
		when(achievementRepository.existsUserAchievement(7, 88)).thenReturn(true);

		ContestDTO result = contestService.getContest(55, firebaseUser);

		assertThat(result.achievement()).isNotNull();
		assertThat(result.achievement().earned()).isTrue();
	}

	// Tình huống: lấy cuộc thi đánh dấu thành tích không earned khi vô danh. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void getContest_marksAchievementNotEarned_whenAnonymous() {
		Community community = new Community("algo-club", "shoutout", true, "", "");
		ReflectionTestUtils.setField(community, "id", 10);
		Contest contest = new Contest(community, "Round 1", "Body", "", Instant.now(), Instant.now().plusSeconds(3600));
		ReflectionTestUtils.setField(contest, "id", 55);
		Achievement achievement = new Achievement(55, "Champion", "Max score", null);
		ReflectionTestUtils.setField(achievement, "id", 88);

		when(contestRepository.findByIdWithCommunity(55)).thenReturn(Optional.of(contest));
		when(userContestRepository.countByIdContestId(55)).thenReturn(3L);
		when(puzzleContestRepository.countByIdContestId(55)).thenReturn(2L);
		when(achievementRepository.findFirstByContestIdOrderByIdAsc(55)).thenReturn(Optional.of(achievement));

		ContestDTO result = contestService.getContest(55, null);

		assertThat(result.achievement()).isNotNull();
		assertThat(result.achievement().earned()).isFalse();
	}

	// Tình huống: xoá cuộc thi kiểm tra quyền xoá achievements và xoá cuộc thi. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void deleteContest_checksPermissionDeletesAchievementsAndDeletesContest() {
		Community community = new Community("algo-club", "shoutout", true, "", "");
		ReflectionTestUtils.setField(community, "id", 10);
		Contest contest = new Contest(community, "Round 1", "Body", "", Instant.now(), Instant.now().plusSeconds(3600));
		ReflectionTestUtils.setField(contest, "id", 55);
		AuthenticatedFirebaseUser firebaseUser = new AuthenticatedFirebaseUser("uid-1", "a@b.com", "alice", null, true, "password");
		User user = new User("a@b.com", "alice", "uid-1", null);
		ReflectionTestUtils.setField(user, "id", 7);

		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(user);
		when(contestRepository.findByIdWithCommunity(55)).thenReturn(Optional.of(contest));

		contestService.deleteContest(55, firebaseUser);

		verify(communityAccessService).requirePermission(7, 10, CommunityPermission.RUN_CONTESTS);
		verify(achievementRepository).deleteByContestId(55);
		verify(contestRepository).delete(contest);
	}
}
