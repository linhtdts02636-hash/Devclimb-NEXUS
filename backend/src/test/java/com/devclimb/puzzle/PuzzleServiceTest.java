package com.devclimb.puzzle;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.contest.Contest;
import com.devclimb.contest.ContestRepository;
import com.devclimb.contest.PuzzleContestRepository;
import com.devclimb.language.Language;
import com.devclimb.language.LanguageRepository;
import com.devclimb.language.PuzzleLanguage;
import com.devclimb.language.PuzzleLanguageRepository;
import com.devclimb.ptag.Ptag;
import com.devclimb.ptag.PtagPuzzleRepository;
import com.devclimb.ptag.PtagRepository;
import com.devclimb.puzzle.CreatePuzzleRequest.PuzzleLanguageRequest;
import com.devclimb.puzzle.CreatePuzzleRequest.TestcaseRequest;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.testcase.TestcaseRepository;
import com.devclimb.user.User;

import jakarta.persistence.EntityManager;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của bài puzzle dịch vụ bằng JUnit 5 và Mockito.
class PuzzleServiceTest {

	@Mock
	private PuzzleRepository puzzleRepository;
	@Mock
	private PuzzleLanguageRepository puzzleLanguageRepository;
	@Mock
	private PtagPuzzleRepository ptagPuzzleRepository;
	@Mock
	private PtagRepository ptagRepository;
	@Mock
	private TestcaseRepository testcaseRepository;
	@Mock
	private LanguageRepository languageRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private ContestRepository contestRepository;
	@Mock
	private PuzzleContestRepository puzzleContestRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private CommunityAccessService communityAccessService;
	@Mock
	private FunctionHeaderValidator functionHeaderValidator;
	@Mock
	private PlatformTransactionManager transactionManager;
	@Mock
	private EntityManager entityManager;

	private PuzzleService puzzleService;
	private User author;
	private Community community;

	@BeforeEach
	void setUp() {
		puzzleService = new PuzzleService(
				puzzleRepository,
				puzzleLanguageRepository,
				ptagPuzzleRepository,
				ptagRepository,
				testcaseRepository,
				languageRepository,
				communityRepository,
				userCommunityRepository,
				contestRepository,
				puzzleContestRepository,
				authenticationService,
				communityAccessService,
				functionHeaderValidator,
				transactionManager,
				entityManager,
				org.mockito.Mockito.mock(com.devclimb.notification.NotificationPublisher.class));
		author = user(1);
		community = community(10, "algo", true, 3);
	}

	// Tình huống: tìm puzzles parses tìm kiếm tokens và từ chối không hợp lệ phân trang hoặc difficulty. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void findPuzzles_parsesSearchTokensAndRejectsInvalidPaginationOrDifficulty() {
		assertErrorCode(() -> puzzleService.findPuzzles(null, null, -1, 10), ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> puzzleService.findPuzzles(null, null, 0, 25), ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> puzzleService.findPuzzles(null, "IMPOSSIBLE", 0, 10), ErrorCode.INVALID_REQUEST);

		Puzzle p = new Puzzle(author, community, PuzzleDifficulty.EASY, "Two Sum", "Find pair");
		ReflectionTestUtils.setField(p, "id", 5);
		when(puzzleRepository.search(
				eq("two sum"),
				eq("EASY"),
				eq("java"),
				eq("python,js"),
				eq("array"),
				eq("dp,graph"),
				eq("hard"),
				eq("c"),
				eq("math"),
				eq(PageRequest.of(0, 10))))
				.thenReturn(List.of(p));
		when(puzzleLanguageRepository.findByPuzzle_IdInOrderByPuzzle_IdAscLanguage_IdAsc(List.of(5)))
				.thenReturn(List.of());
		when(ptagPuzzleRepository.findTagNamesByPuzzleIds(List.of(5)))
				.thenReturn(List.<Object[]>of(new Object[] { 5, "array" }));

		List<PuzzleDTO> found = puzzleService.findPuzzles(
				"two sum :java :python||:js #array #dp||#graph -hard -:c -#math",
				"easy",
				0,
				10);

		assertThat(found).hasSize(1);
		assertThat(found.get(0).title()).isEqualTo("Two Sum");
		assertThat(found.get(0).tags()).containsExactly("array");
	}

	// Tình huống: tìm bằng cộng đồng tên enforces privacy cho riêng tư communities. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void findByCommunityName_enforcesPrivacyForPrivateCommunities() {
		when(authenticationService.findCurrentUser(any())).thenReturn(author);
		Community secret = community(20, "secret", false, 3);
		when(communityRepository.findByNameAndActiveTrue("secret")).thenReturn(Optional.of(secret));
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(1, 20)).thenReturn(false);

		assertErrorCode(() -> puzzleService.findByCommunityName(firebaseUser(), "secret"),
				ErrorCode.COMMUNITY_NOT_FOUND);
	}

	// Tình huống: tìm bài puzzle trả về DTO hoặc ném không found. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void findPuzzle_returnsDtoOrThrowsNotFound() {
		when(puzzleRepository.findById(99)).thenReturn(Optional.empty());
		assertErrorCode(() -> puzzleService.findPuzzle(99), ErrorCode.PUZZLE_NOT_FOUND);

		Puzzle p = new Puzzle(author, community, PuzzleDifficulty.MEDIUM, "Climb", "Steps");
		ReflectionTestUtils.setField(p, "id", 9);
		when(puzzleRepository.findById(9)).thenReturn(Optional.of(p));
		when(puzzleLanguageRepository.findByPuzzle_IdOrderByLanguage_IdAsc(9)).thenReturn(List.of());
		when(ptagPuzzleRepository.findTagNamesByPuzzleIds(List.of(9))).thenReturn(List.of());

		assertThat(puzzleService.findPuzzle(9).title()).isEqualTo("Climb");
	}

	// Tình huống: tạo bài puzzle xác thực cuộc thi language duplicates và lưu. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void createPuzzle_validatesContestLanguageDuplicatesAndPersists() {
		when(authenticationService.findCurrentUser(any())).thenReturn(author);
		when(communityRepository.findById(10)).thenReturn(Optional.of(community));

		// Contest thuộc cộng đồng khác bị từ chối.
		Community otherCommunity = community(99, "other", true, 3);
		Contest otherContest = new Contest(otherCommunity, "C", "Body", null, Instant.now(),
				Instant.now().plusSeconds(3600));
		when(contestRepository.findByIdWithCommunity(50)).thenReturn(Optional.of(otherContest));
		CreatePuzzleRequest wrongContest = new CreatePuzzleRequest(
				"Title", PuzzleDifficulty.EASY, "Content", 10,
				List.of(new PuzzleLanguageRequest(1, "def f():")),
				List.of(), List.of(new TestcaseRequest("1", "1")), 50, 100);
		assertErrorCode(() -> puzzleService.createPuzzle(wrongContest, firebaseUser()),
				ErrorCode.CONTEST_COMMUNITY_MISMATCH);

		// Ngôn ngữ bị trùng bị từ chối.
		CreatePuzzleRequest dupLang = new CreatePuzzleRequest(
				"Title", PuzzleDifficulty.EASY, "Content", 10,
				List.of(new PuzzleLanguageRequest(1, "def f():"), new PuzzleLanguageRequest(1, "def g():")),
				List.of(), List.of(new TestcaseRequest("1", "1")), null, null);
		assertErrorCode(() -> puzzleService.createPuzzle(dupLang, firebaseUser()),
				ErrorCode.PUZZLE_LANGUAGE_INVALID);

		// Trường hợp hợp lệ: chuẩn hoá tag, gọi validator và lưu puzzle.
		Language py = new Language(71, "Python");
		ReflectionTestUtils.setField(py, "id", 1);
		when(languageRepository.findAllById(any())).thenReturn(List.of(py));
		when(entityManager.getReference(User.class, 1)).thenReturn(author);
		when(entityManager.getReference(Community.class, 10)).thenReturn(community);
		when(entityManager.getReference(Language.class, 1)).thenReturn(py);
		Ptag tag = new Ptag("dynamic-programming");
		when(ptagRepository.findByNameIn(List.of("dynamic-programming"))).thenReturn(List.of(tag));

		CreatePuzzleRequest valid = new CreatePuzzleRequest(
				"  Fibonacci  ", PuzzleDifficulty.EASY, "  Compute nth  ", 10,
				List.of(new PuzzleLanguageRequest(1, "def fib(n):")),
				List.of(" Dynamic   Programming ", "dynamic programming"),
				List.of(new TestcaseRequest("5", "5")),
				null, null);

		PuzzleDTO created = puzzleService.createPuzzle(valid, firebaseUser());

		verify(communityAccessService, atLeastOnce()).requirePermission(1, 10, CommunityPermission.CREATE_PUZZLES);
		verify(functionHeaderValidator).validate(any());
		verify(ptagRepository).insertIfAbsent("dynamic-programming");
		assertThat(created.title()).isEqualTo("Fibonacci");
		assertThat(created.tags()).containsExactly("dynamic-programming");
	}
}
