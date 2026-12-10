package com.devclimb.submission;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;

import com.devclimb.achievement.AchievementAwardService;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.judge0.Judge0Client;
import com.devclimb.judge0.Judge0Exception;
import com.devclimb.judge0.Judge0TimeoutException;
import com.devclimb.language.Language;
import com.devclimb.language.PuzzleLanguage;
import com.devclimb.language.PuzzleLanguageId;
import com.devclimb.language.PuzzleLanguageRepository;
import com.devclimb.puzzle.Puzzle;
import com.devclimb.puzzle.PuzzleDifficulty;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.testcase.Testcase;
import com.devclimb.testcase.TestcaseRepository;
import com.devclimb.user.User;

import jakarta.persistence.EntityManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của bài nộp dịch vụ bằng JUnit 5 và Mockito.
class SubmissionServiceTest {

	private static final ObjectMapper JSON = new ObjectMapper();

	@Mock
	private PuzzleLanguageRepository puzzleLanguageRepository;
	@Mock
	private PuzzleRepository puzzleRepository;
	@Mock
	private TestcaseRepository testcaseRepository;
	@Mock
	private SubmissionRepository submissionRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private AchievementAwardService achievementAwardService;
	@Mock
	private SubmissionWrapper submissionWrapper;
	@Mock
	private Judge0Client judge0Client;
	@Mock
	private PlatformTransactionManager transactionManager;
	@Mock
	private EntityManager entityManager;

	private SubmissionService submissionService;
	private AuthenticatedFirebaseUser firebaseUser;
	private User submitter;
	private Puzzle puzzle;
	private Language python;

	@BeforeEach
	void setUp() {
		submissionService = new SubmissionService(
				puzzleLanguageRepository,
				puzzleRepository,
				testcaseRepository,
				submissionRepository,
				authenticationService,
				achievementAwardService,
				submissionWrapper,
				judge0Client,
				transactionManager,
				entityManager);

		firebaseUser = new AuthenticatedFirebaseUser("uid-1", "u@devclimb.dev", "User", "", true, "password");
		submitter = user(12);
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(submitter);

		puzzle = new Puzzle(submitter, null, PuzzleDifficulty.EASY, "Two Sum", "Find pair");
		ReflectionTestUtils.setField(puzzle, "id", 7);

		python = new Language(71, "Python");
		ReflectionTestUtils.setField(python, "id", 1);
	}

	private void givenPuzzleLanguageAndTestcases(List<Testcase> testcases) {
		PuzzleLanguage pl = new PuzzleLanguage(puzzle, python, "def solve(x):");
		when(puzzleLanguageRepository.findById(new PuzzleLanguageId(7, 1))).thenReturn(Optional.of(pl));
		when(testcaseRepository.findByPuzzle_IdOrderByIdAsc(7)).thenReturn(testcases);
	}

	private List<Testcase> sampleTestcases() {
		Testcase t1 = new Testcase(puzzle, "1", "2");
		ReflectionTestUtils.setField(t1, "id", 101);
		Testcase t2 = new Testcase(puzzle, "2", "4");
		ReflectionTestUtils.setField(t2, "id", 102);
		return List.of(t1, t2);
	}

	private JsonNode judge0Result(int statusId, String description, String stdout, String stderr,
			String compileOutput, String time, Long memory) throws Exception {
		String json = String.format(
				"{\"status\":{\"id\":%d,\"description\":\"%s\"},\"stdout\":%s,\"stderr\":%s,\"compile_output\":%s,\"time\":%s,\"memory\":%s}",
				statusId,
				description,
				stdout == null ? "null" : "\"" + Base64.getEncoder().encodeToString(stdout.getBytes(StandardCharsets.UTF_8)) + "\"",
				stderr == null ? "null" : "\"" + Base64.getEncoder().encodeToString(stderr.getBytes(StandardCharsets.UTF_8)) + "\"",
				compileOutput == null ? "null" : "\"" + Base64.getEncoder().encodeToString(compileOutput.getBytes(StandardCharsets.UTF_8)) + "\"",
				time == null ? "null" : "\"" + time + "\"",
				memory == null ? "null" : memory.toString());
		return JSON.readTree(json);
	}

	private void stubSubmissionSave(int savedId) {
		when(entityManager.getReference(Puzzle.class, 7)).thenReturn(puzzle);
		when(entityManager.getReference(User.class, 12)).thenReturn(submitter);
		when(submissionRepository.saveAndFlush(any(Submission.class))).thenAnswer(inv -> {
			Submission s = inv.getArgument(0);
			ReflectionTestUtils.setField(s, "id", savedId);
			return s;
		});
	}

	// Tình huống: nộp ném khi bài puzzle language hoặc testcases thiếu. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void submit_throwsWhenPuzzleLanguageOrTestcasesMissing() {
		when(puzzleLanguageRepository.findById(new PuzzleLanguageId(7, 1))).thenReturn(Optional.empty());
		assertErrorCode(() -> submissionService.submit(new SubmitCodeRequest(7, 1, "code"), firebaseUser),
				ErrorCode.PUZZLE_LANGUAGE_NOT_FOUND);

		PuzzleLanguage pl = new PuzzleLanguage(puzzle, python, "def solve(x):");
		when(puzzleLanguageRepository.findById(new PuzzleLanguageId(7, 1))).thenReturn(Optional.of(pl));
		when(testcaseRepository.findByPuzzle_IdOrderByIdAsc(7)).thenReturn(List.of());
		assertErrorCode(() -> submissionService.submit(new SubmitCodeRequest(7, 1, "code"), firebaseUser),
				ErrorCode.TESTCASES_NOT_FOUND);
	}

	// Tình huống: nộp grades được chấp nhận và computes max time và memory. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void submit_gradesAcceptedAndComputesMaxTimeAndMemory() throws Exception {
		givenPuzzleLanguageAndTestcases(sampleTestcases());
		when(submissionWrapper.wrap("def solve(x): return x*2", 71, "solve")).thenReturn("wrapped");
		when(judge0Client.submitBatch(anyString(), anyInt(), any())).thenReturn(List.of("t1", "t2"));
		when(judge0Client.awaitBatch(List.of("t1", "t2"))).thenReturn(List.of(
				judge0Result(3, "Accepted", "2\n", null, null, "0.012", 1024L),
				judge0Result(3, "Accepted", "4 ", null, null, "0.025", 2048L)));
		stubSubmissionSave(900);

		SubmissionResult result = submissionService.submit(new SubmitCodeRequest(7, 1, "def solve(x): return x*2"),
				firebaseUser);

		assertThat(result.submissionId()).isEqualTo(900);
		assertThat(result.status()).isEqualTo(SubmissionStatus.ACCEPTED);
		assertThat(result.passed()).isTrue();
		assertThat(result.testCount()).isEqualTo(2);
		assertThat(result.testPassed()).isEqualTo(2);
		assertThat(result.testFailed()).isZero();
		assertThat(result.time()).isEqualTo(0.025);
		assertThat(result.memory()).isEqualTo(2048L);
	}

	// Tình huống: nộp grades sai answer có failed testcase details. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void submit_gradesWrongAnswerWithFailedTestcaseDetails() throws Exception {
		givenPuzzleLanguageAndTestcases(sampleTestcases());
		when(submissionWrapper.wrap(anyString(), anyInt(), anyString())).thenReturn("wrapped");
		when(judge0Client.submitBatch(anyString(), anyInt(), any())).thenReturn(List.of("t1", "t2"));
		when(judge0Client.awaitBatch(List.of("t1", "t2"))).thenReturn(List.of(
				judge0Result(3, "Accepted", "2", null, null, "0.010", 512L),
				judge0Result(4, "Wrong Answer", "99", null, null, "0.015", 512L)));
		stubSubmissionSave(901);

		SubmissionResult result = submissionService.submit(new SubmitCodeRequest(7, 1, "code"), firebaseUser);

		assertThat(result.status()).isEqualTo(SubmissionStatus.WRONG_ANSWER);
		assertThat(result.passed()).isFalse();
		assertThat(result.testPassed()).isEqualTo(1);
		assertThat(result.failed()).hasSize(1);
		assertThat(result.failed().get(0).got()).isEqualTo("99");
	}

	// Tình huống: nộp prioritizes compile lỗi trên runtime lỗi và time giới hạn. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void submit_prioritizesCompileErrorOverRuntimeErrorAndTimeLimit() throws Exception {
		givenPuzzleLanguageAndTestcases(sampleTestcases());
		when(submissionWrapper.wrap(anyString(), anyInt(), anyString())).thenReturn("wrapped");
		when(judge0Client.submitBatch(anyString(), anyInt(), any())).thenReturn(List.of("t1", "t2"));
		when(judge0Client.awaitBatch(List.of("t1", "t2"))).thenReturn(List.of(
				judge0Result(7, "Runtime Error", "", "boom", null, "0.010", 512L),
				judge0Result(6, "Compilation Error", "", null, "syntax error", "0.000", 0L)));
		stubSubmissionSave(902);

		SubmissionResult result = submissionService.submit(new SubmitCodeRequest(7, 1, "code"), firebaseUser);

		assertThat(result.status()).isEqualTo(SubmissionStatus.COMPILE_ERROR);
		assertThat(result.error()).isTrue();
		assertThat(result.compileOutput()).isEqualTo("syntax error");
	}

	// Tình huống: nộp grades time giới hạn và runtime lỗi. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void submit_gradesTimeLimitAndRuntimeError() throws Exception {
		givenPuzzleLanguageAndTestcases(sampleTestcases());
		when(submissionWrapper.wrap(anyString(), anyInt(), anyString())).thenReturn("wrapped");
		when(judge0Client.submitBatch(anyString(), anyInt(), any())).thenReturn(List.of("t1", "t2"));
		when(judge0Client.awaitBatch(List.of("t1", "t2"))).thenReturn(List.of(
				judge0Result(3, "Accepted", "2", null, null, "0.010", 512L),
				judge0Result(5, "Time Limit Exceeded", "", null, null, "2.000", 512L)));
		stubSubmissionSave(903);

		SubmissionResult tle = submissionService.submit(new SubmitCodeRequest(7, 1, "code"), firebaseUser);
		assertThat(tle.status()).isEqualTo(SubmissionStatus.TIME_LIMIT);

		when(judge0Client.awaitBatch(List.of("t1", "t2"))).thenReturn(List.of(
				judge0Result(3, "Accepted", "2", null, null, "0.010", 512L),
				judge0Result(11, "Runtime Error (NZEC)", "", "ZeroDivisionError", null, "0.010", 512L)));
		stubSubmissionSave(904);

		SubmissionResult rte = submissionService.submit(new SubmitCodeRequest(7, 1, "code"), firebaseUser);
		assertThat(rte.status()).isEqualTo(SubmissionStatus.RUNTIME_ERROR);
		assertThat(rte.stderr()).isEqualTo("ZeroDivisionError");
	}

	// Tình huống: nộp maps Judge0 timeout và ngoại lệ không có saving. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void submit_mapsJudge0TimeoutAndExceptionWithoutSaving() {
		givenPuzzleLanguageAndTestcases(sampleTestcases());
		when(submissionWrapper.wrap(anyString(), anyInt(), anyString())).thenReturn("wrapped");
		when(judge0Client.submitBatch(anyString(), anyInt(), any())).thenReturn(List.of("t1", "t2"));

		when(judge0Client.awaitBatch(List.of("t1", "t2"))).thenThrow(new Judge0TimeoutException("slow"));
		assertErrorCode(() -> submissionService.submit(new SubmitCodeRequest(7, 1, "code"), firebaseUser),
				ErrorCode.JUDGE0_TIMEOUT);

		doThrow(new Judge0Exception("down")).when(judge0Client).awaitBatch(List.of("t1", "t2"));
		assertErrorCode(() -> submissionService.submit(new SubmitCodeRequest(7, 1, "code"), firebaseUser),
				ErrorCode.JUDGE0_UNAVAILABLE);

		verify(submissionRepository, never()).save(any());
	}
}
