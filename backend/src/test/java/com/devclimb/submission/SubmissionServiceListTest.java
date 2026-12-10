package com.devclimb.submission;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.achievement.AchievementAwardService;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.judge0.Judge0Client;
import com.devclimb.language.PuzzleLanguageRepository;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.testcase.TestcaseRepository;
import com.devclimb.user.User;

import jakarta.persistence.EntityManager;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của bài nộp dịch vụ danh sách bằng JUnit 5 và Mockito.
class SubmissionServiceListTest {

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
	private User user;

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
		user = new User("u@devclimb.dev", "User", "uid-1", "");
		ReflectionTestUtils.setField(user, "id", 12);
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(user);
	}

	// Tình huống: danh sách cho bài puzzle ném bài puzzle không found khi bài puzzle không thực hiện exist. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void listForPuzzle_throwsPuzzleNotFound_whenPuzzleDoesNotExist() {
		when(puzzleRepository.existsById(404)).thenReturn(false);

		assertThatThrownBy(() -> submissionService.listForPuzzle(404, firebaseUser))
				.isInstanceOf(ApiException.class)
				.extracting(ex -> ((ApiException) ex).getErrorCode())
				.isEqualTo(ErrorCode.PUZZLE_NOT_FOUND);

		verifyNoInteractions(submissionRepository);
	}

	// Tình huống: danh sách cho bài puzzle trả về hiện tại người dùng bài nộp cards. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listForPuzzle_returnsCurrentUsersSubmissionCards() {
		when(puzzleRepository.existsById(7)).thenReturn(true);
		List<SubmissionCardDTO> expected = List.of(
				new SubmissionCardDTO(SubmissionStatus.ACCEPTED, 18, Instant.parse("2026-11-23T06:40:00Z"), "def solve(): pass"),
				new SubmissionCardDTO(SubmissionStatus.WRONG_ANSWER, 24, Instant.parse("2026-11-23T05:12:00Z"), "def solve(): return 0"));
		when(submissionRepository.findCardsByUserAndPuzzle(12, 7)).thenReturn(expected);

		List<SubmissionCardDTO> actual = submissionService.listForPuzzle(7, firebaseUser);

		assertThat(actual).containsExactlyElementsOf(expected);
	}
}
