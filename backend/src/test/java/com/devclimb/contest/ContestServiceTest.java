package com.devclimb.contest;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.achievement.AchievementAwardService;
import com.devclimb.achievement.AchievementRepository;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.language.PuzzleLanguageRepository;
import com.devclimb.ptag.PtagPuzzleRepository;
import com.devclimb.puzzle.Puzzle;
import com.devclimb.puzzle.PuzzleDifficulty;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.upload.ImageUploadService;
import com.devclimb.user.User;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của cuộc thi dịch vụ bằng JUnit 5 và Mockito.
class ContestServiceTest {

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
	@Mock
	private com.devclimb.notification.NotificationPublisher notificationPublisher;

	@InjectMocks
	private ContestService contestService;

	private User actor;
	private Community community;

	@BeforeEach
	void setUp() {
		actor = user(3);
		community = community(10, "algo", true, 3);
	}

	// Tình huống: lấy cuộc thi trả về DTO hoặc ném không found. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void getContest_returnsDtoOrThrowsNotFound() {
		when(contestRepository.findByIdWithCommunity(99)).thenReturn(Optional.empty());
		assertErrorCode(() -> contestService.getContest(99), ErrorCode.CONTEST_NOT_FOUND);

		Contest contest = new Contest(community, "Spring Cup", "Body", null,
				Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600));
		ReflectionTestUtils.setField(contest, "id", 5);
		when(contestRepository.findByIdWithCommunity(5)).thenReturn(Optional.of(contest));
		when(userContestRepository.countByIdContestId(5)).thenReturn(12L);
		when(puzzleContestRepository.countByIdContestId(5)).thenReturn(4L);

		ContestDTO dto = contestService.getContest(5);
		assertThat(dto.title()).isEqualTo("Spring Cup");
		assertThat(dto.registeredCount()).isEqualTo(12L);
		assertThat(dto.puzzleCount()).isEqualTo(4L);
	}

	// Tình huống: tạo và cập nhật cuộc thi xác thực permissions và schedule. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void createAndUpdateContest_validatePermissionsAndSchedule() {
		when(authenticationService.findCurrentUser(any())).thenReturn(actor);
		when(communityRepository.findById(10)).thenReturn(Optional.of(community));

		Instant start = Instant.now().plusSeconds(600);
		Instant end = Instant.now().plusSeconds(3600);

		assertErrorCode(() -> contestService.createContest(
				new CreateContestRequest("Cup", "Desc", null, end, start, 10), firebaseUser()),
				ErrorCode.CONTEST_SCHEDULE_INVALID);

		when(imageUploadService.requireOwnedUrl("https://cdn.example.com/contests/3/b.png",
				ImageUploadService.CONTEST_IMAGE_FOLDER))
				.thenReturn("https://cdn.example.com/contests/3/b.png");
		when(contestRepository.saveAndFlush(any(Contest.class))).thenAnswer(inv -> {
			Contest saved = inv.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 21);
			return saved;
		});

		ContestDTO created = contestService.createContest(
				new CreateContestRequest("  Cup  ", "  Desc  ", "https://cdn.example.com/contests/3/b.png",
						start, end, 10),
				firebaseUser());

		verify(communityAccessService, atLeastOnce()).requirePermission(3, 10, CommunityPermission.RUN_CONTESTS);
		assertThat(created.id()).isEqualTo(21);
		assertThat(created.title()).isEqualTo("Cup");

		Contest existing = new Contest(community, "Old", "Old", null, start, end);
		ReflectionTestUtils.setField(existing, "id", 21);
		when(contestRepository.findByIdWithCommunity(21)).thenReturn(Optional.of(existing));
		when(userContestRepository.countByIdContestId(21)).thenReturn(2L);
		when(puzzleContestRepository.countByIdContestId(21)).thenReturn(1L);

		ContestDTO updated = contestService.updateContest(21,
				new UpdateContestRequest("New Cup", "New Desc", null, start, end.plusSeconds(600), null),
				firebaseUser());
		assertThat(updated.title()).isEqualTo("New Cup");
		assertThat(updated.registeredCount()).isEqualTo(2L);
	}

	// Tình huống: join cuộc thi từ chối ended cuộc thi và là lặp lại không đổi cho existing contestant. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void joinContest_rejectsEndedContestAndIsIdempotentForExistingContestant() {
		when(authenticationService.findCurrentUser(any())).thenReturn(actor);

		Contest ended = new Contest(community, "Past", "Body", null,
				Instant.now().minusSeconds(7200), Instant.now().minusSeconds(60));
		when(contestRepository.findById(1)).thenReturn(Optional.of(ended));
		assertErrorCode(() -> contestService.joinContest(1, firebaseUser()), ErrorCode.CONTEST_ENDED);

		Contest open = new Contest(community, "Open", "Body", null,
				Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600));
		ReflectionTestUtils.setField(open, "id", 2);
		when(contestRepository.findById(2)).thenReturn(Optional.of(open));
		when(userContestRepository.existsByIdUserIdAndIdContestId(3, 2)).thenReturn(true);
		when(userContestRepository.calculateUserContestPoints(3, 2)).thenReturn(150L);

		ContestantDTO contestant = contestService.joinContest(2, firebaseUser());
		verify(userContestRepository, never()).save(any());
		assertThat(contestant.points()).isEqualTo(150L);
	}

	// Tình huống: danh sách contestants và puzzles map views và solved state. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listContestantsAndPuzzles_mapViewsAndSolvedState() {
		ContestantView row = mock(ContestantView.class);
		when(row.getUserId()).thenReturn(3);
		when(row.getUserName()).thenReturn("user3");
		when(row.getIsAdmin()).thenReturn(false);
		when(row.getPoints()).thenReturn(200L);
		when(contestRepository.existsById(2)).thenReturn(true);
		when(userContestRepository.findContestantsByContestId(2)).thenReturn(List.of(row));

		assertThat(contestService.listContestants(2)).hasSize(1);

		Puzzle p = new Puzzle(actor, community, PuzzleDifficulty.EASY, "Two Sum", "Desc");
		ReflectionTestUtils.setField(p, "id", 8);
		Contest open = new Contest(community, "Open", "Body", null,
				Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600));
		PuzzleContest pc = new PuzzleContest(p, open, 100);
		when(puzzleContestRepository.findByContestIdWithPuzzle(2)).thenReturn(List.of(pc));
		when(puzzleLanguageRepository.findByPuzzle_IdInOrderByPuzzle_IdAscLanguage_IdAsc(List.of(8)))
				.thenReturn(List.of());
		when(ptagPuzzleRepository.findTagNamesByPuzzleIds(List.of(8))).thenReturn(List.of());
		when(authenticationService.findCurrentUser(any())).thenReturn(actor);
		when(submissionRepository.findSolvedPuzzleIds(3, List.of(8))).thenReturn(java.util.Set.of(8));

		List<ContestPuzzleDTO> puzzles = contestService.listContestPuzzles(2, firebaseUser());
		assertThat(puzzles).hasSize(1);
		assertThat(puzzles.get(0).solved()).isTrue();
	}
}
