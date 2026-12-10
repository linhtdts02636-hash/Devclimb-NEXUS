package com.devclimb.statistics;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.CommunityRepository;
import com.devclimb.post.PostRepository;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.statistics.AdminStatisticsDTO.BreakdownItemDTO;
import com.devclimb.statistics.AdminStatisticsDTO.TrendPointDTO;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

// Kiểm tra service với repository được mock để không phụ thuộc dữ liệu thật:
// quyền admin, range mặc định, validate ngày và cách tính successRate.
@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của quản trị thống kê dịch vụ bằng JUnit 5 và Mockito.
class AdminStatisticsServiceTest {

	private static final ZoneId STATISTICS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	@Mock
	private UserRepository userRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private PostRepository postRepository;
	@Mock
	private PuzzleRepository puzzleRepository;
	@Mock
	private SubmissionRepository submissionRepository;
	@Mock
	private AuthenticationService authenticationService;

	private AdminStatisticsService service;
	private AuthenticatedFirebaseUser firebaseUser;
	private User admin;

	@BeforeEach
	void setUp() {
		service = new AdminStatisticsService(
				userRepository,
				communityRepository,
				postRepository,
				puzzleRepository,
				submissionRepository,
				authenticationService);
		firebaseUser = firebaseUser();
		admin = user(6);
		ReflectionTestUtils.setField(admin, "admin", true);
		// lenient vì test thiếu token không đi tới bước tra user.
		lenient().when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(admin);
	}

	// Tình huống: trả về tất cả sections cho platform quản trị. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void returnsAllSectionsForPlatformAdmin() {
		when(userRepository.count()).thenReturn(8L);
		when(userRepository.countCreatedBetween(any(), any())).thenReturn(2L);
		when(userRepository.countActive()).thenReturn(8L);
		when(userRepository.countLocked()).thenReturn(0L);
		when(communityRepository.count()).thenReturn(11L);
		when(communityRepository.countCreatedBetween(any(), any())).thenReturn(1L);
		when(communityRepository.countPublic()).thenReturn(9L);
		when(communityRepository.countPrivate()).thenReturn(2L);
		when(postRepository.countCommunityPosts()).thenReturn(52L);
		when(postRepository.countCommunityPostsCreatedBetween(any(), any())).thenReturn(4L);
		when(puzzleRepository.count()).thenReturn(27L);
		when(puzzleRepository.countCreatedBetween(any(), any())).thenReturn(5L);
		when(puzzleRepository.countByDifficulty()).thenReturn(List.of(
				new Object[] { "EASY", 7L },
				new Object[] { "MEDIUM", 17L },
				new Object[] { "HARD", 3L }));
		when(submissionRepository.countAllSubmissions()).thenReturn(66L);
		when(submissionRepository.countSuccessfulSubmissions()).thenReturn(27L);

		AdminStatisticsDTO result = service.getStatistics(firebaseUser, "2026-11-03", "2026-12-02");

		assertThat(result.range().from()).isEqualTo("2026-11-03");
		assertThat(result.range().to()).isEqualTo("2026-12-02");
		assertThat(result.range().timezone()).isEqualTo("Asia/Ho_Chi_Minh");
		assertThat(result.users().total()).isEqualTo(8L);
		assertThat(result.users().newInRange()).isEqualTo(2L);
		assertThat(result.users().active()).isEqualTo(8L);
		assertThat(result.users().locked()).isZero();
		assertThat(result.communities().total()).isEqualTo(11L);
		assertThat(result.communities().newInRange()).isEqualTo(1L);
		assertThat(result.communities().byVisibility()).containsExactly(
				new BreakdownItemDTO("PUBLIC", 9L),
				new BreakdownItemDTO("PRIVATE", 2L));
		assertThat(result.posts().total()).isEqualTo(52L);
		assertThat(result.posts().newInRange()).isEqualTo(4L);
		assertThat(result.puzzles().total()).isEqualTo(27L);
		assertThat(result.puzzles().newInRange()).isEqualTo(5L);
		assertThat(result.puzzles().byDifficulty()).containsExactly(
				new BreakdownItemDTO("EASY", 7L),
				new BreakdownItemDTO("MEDIUM", 17L),
				new BreakdownItemDTO("HARD", 3L));
		assertThat(result.puzzles().submissions().total()).isEqualTo(66L);
		assertThat(result.puzzles().submissions().successful()).isEqualTo(27L);
		assertThat(result.puzzles().submissions().successRate()).isEqualTo(0.4091);
	}

	// Non-admin phải bị chặn trước khi bất kỳ repository nào được gọi.
	// Tình huống: từ chối không quản trị trước querying thống kê. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void rejectsNonAdminBeforeQueryingStatistics() {
		User regularUser = user(9);
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(regularUser);

		assertErrorCode(() -> service.getStatistics(firebaseUser, null, null), ErrorCode.ADMIN_ACCESS_DENIED);

		verifyNoInteractions(userRepository, communityRepository, postRepository, puzzleRepository, submissionRepository);
	}

	// Tình huống: dùng thirty day default range trong vietnam time. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void usesThirtyDayDefaultRangeInVietnamTime() {
		stubEmptyStatistics();

		AdminStatisticsDTO result = service.getStatistics(firebaseUser, null, null);

		LocalDate today = LocalDate.now(STATISTICS_ZONE);
		LocalDate expectedFrom = today.minusDays(29);
		assertThat(result.range().from()).isEqualTo(expectedFrom.toString());
		assertThat(result.range().to()).isEqualTo(today.toString());
		assertThat(result.range().timezone()).isEqualTo("Asia/Ho_Chi_Minh");

		Instant expectedStart = expectedFrom.atStartOfDay(STATISTICS_ZONE).toInstant();
		Instant expectedEndExclusive = today.plusDays(1).atStartOfDay(STATISTICS_ZONE).toInstant();
		verify(userRepository).countCreatedBetween(expectedStart, expectedEndExclusive);
		verify(communityRepository).countCreatedBetween(expectedStart, expectedEndExclusive);
		verify(postRepository).countCommunityPostsCreatedBetween(expectedStart, expectedEndExclusive);
		verify(puzzleRepository).countCreatedBetween(expectedStart, expectedEndExclusive);
	}

	// Tình huống: trả về không thành công rate khi there là không bài nộp. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void returnsZeroSuccessRateWhenThereAreNoSubmissions() {
		stubEmptyStatistics();

		AdminStatisticsDTO result = service.getStatistics(firebaseUser, null, null);

		assertThat(result.puzzles().submissions().total()).isZero();
		assertThat(result.puzzles().submissions().successful()).isZero();
		assertThat(result.puzzles().submissions().successRate()).isZero();
		assertThat(result.puzzles().submissions().newInRange()).isZero();
		assertThat(result.communities().byVisibility()).containsExactly(
				new BreakdownItemDTO("PUBLIC", 0L),
				new BreakdownItemDTO("PRIVATE", 0L));
		assertThat(result.puzzles().byDifficulty()).containsExactly(
				new BreakdownItemDTO("EASY", 0L),
				new BreakdownItemDTO("MEDIUM", 0L),
				new BreakdownItemDTO("HARD", 0L));
	}

	// Tình huống: builds daily trends và previous period deltas. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void buildsDailyTrendsAndPreviousPeriodDeltas() {
		LocalDate from = LocalDate.of(2026, 11, 1);
		LocalDate to = LocalDate.of(2026, 11, 3);
		Instant start = from.atStartOfDay(STATISTICS_ZONE).toInstant();
		Instant endExclusive = to.plusDays(1).atStartOfDay(STATISTICS_ZONE).toInstant();
		Instant previousStart = LocalDate.of(2026, 10, 29).atStartOfDay(STATISTICS_ZONE).toInstant();

		when(userRepository.count()).thenReturn(8L);
		when(userRepository.countCreatedBetween(start, endExclusive)).thenReturn(3L);
		when(userRepository.countCreatedBetween(previousStart, start)).thenReturn(1L);
		when(userRepository.countDailyCreatedBetween("2026-11-01", "2026-11-04"))
				.thenReturn(List.of(
						new Object[] { "2026-11-01", 2L },
						new Object[] { "2026-11-03", 1L }));
		when(userRepository.countActive()).thenReturn(7L);
		when(userRepository.countLocked()).thenReturn(1L);

		when(communityRepository.count()).thenReturn(11L);
		when(communityRepository.countCreatedBetween(start, endExclusive)).thenReturn(2L);
		when(communityRepository.countCreatedBetween(previousStart, start)).thenReturn(1L);
		when(communityRepository.countDailyCreatedBetween("2026-11-01", "2026-11-04"))
				.thenReturn(List.<Object[]>of(new Object[] { "2026-11-02", 2L }));
		when(communityRepository.countPublic()).thenReturn(9L);
		when(communityRepository.countPrivate()).thenReturn(2L);

		when(postRepository.countCommunityPosts()).thenReturn(52L);
		when(postRepository.countCommunityPostsCreatedBetween(start, endExclusive)).thenReturn(5L);
		when(postRepository.countCommunityPostsCreatedBetween(previousStart, start)).thenReturn(2L);
		when(postRepository.countDailyCommunityPostsCreatedBetween("2026-11-01", "2026-11-04"))
				.thenReturn(List.<Object[]>of(new Object[] { "2026-11-01", 5L }));

		when(puzzleRepository.count()).thenReturn(27L);
		when(puzzleRepository.countCreatedBetween(start, endExclusive)).thenReturn(4L);
		when(puzzleRepository.countByDifficulty()).thenReturn(List.of(
				new Object[] { "EASY", 7L },
				new Object[] { "MEDIUM", 17L },
				new Object[] { "HARD", 3L }));

		when(submissionRepository.countAllSubmissions()).thenReturn(66L);
		when(submissionRepository.countSuccessfulSubmissions()).thenReturn(27L);
		when(submissionRepository.countSubmissionsBetween(start, endExclusive)).thenReturn(4L);
		when(submissionRepository.countSubmissionsBetween(previousStart, start)).thenReturn(0L);
		when(submissionRepository.countDailySubmissionsBetween("2026-11-01", "2026-11-04"))
				.thenReturn(List.<Object[]>of(new Object[] { "2026-11-03", 4L }));

		AdminStatisticsDTO result = service.getStatistics(firebaseUser, "2026-11-01", "2026-11-03");

		assertThat(result.users().trend().previousInRange()).isEqualTo(1L);
		assertThat(result.users().trend().changeRate()).isEqualTo(2.0);
		assertThat(result.users().trend().points()).containsExactly(
				new TrendPointDTO("2026-11-01", 2L),
				new TrendPointDTO("2026-11-02", 0L),
				new TrendPointDTO("2026-11-03", 1L));

		assertThat(result.communities().trend().previousInRange()).isEqualTo(1L);
		assertThat(result.communities().trend().changeRate()).isEqualTo(1.0);
		assertThat(result.communities().trend().points()).containsExactly(
				new TrendPointDTO("2026-11-01", 0L),
				new TrendPointDTO("2026-11-02", 2L),
				new TrendPointDTO("2026-11-03", 0L));

		assertThat(result.posts().trend().previousInRange()).isEqualTo(2L);
		assertThat(result.posts().trend().changeRate()).isEqualTo(1.5);
		assertThat(result.posts().trend().points()).containsExactly(
				new TrendPointDTO("2026-11-01", 5L),
				new TrendPointDTO("2026-11-02", 0L),
				new TrendPointDTO("2026-11-03", 0L));

		assertThat(result.puzzles().submissions().newInRange()).isEqualTo(4L);
		assertThat(result.puzzles().submissions().trend().previousInRange()).isZero();
		assertThat(result.puzzles().submissions().trend().changeRate()).isNull();
		assertThat(result.puzzles().submissions().trend().points()).containsExactly(
				new TrendPointDTO("2026-11-01", 0L),
				new TrendPointDTO("2026-11-02", 0L),
				new TrendPointDTO("2026-11-03", 4L));
	}

	// Tình huống: từ chối chỉ một date parameter. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void rejectsOnlyOneDateParameter() {
		assertErrorCode(() -> service.getStatistics(firebaseUser, "2026-12-01", null),
				ErrorCode.INCOMPLETE_DATE_RANGE);
	}

	// Tình huống: từ chối không hợp lệ date format. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void rejectsInvalidDateFormat() {
		assertErrorCode(() -> service.getStatistics(firebaseUser, "12/01/2026", "2026-12-02"),
				ErrorCode.INVALID_DATE_FORMAT);
	}

	// Tình huống: từ chối từ sau đến. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void rejectsFromAfterTo() {
		assertErrorCode(() -> service.getStatistics(firebaseUser, "2026-12-03", "2026-12-02"),
				ErrorCode.DATE_RANGE_REVERSED);
	}

	// Tình huống: từ chối đến date trong the future. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void rejectsToDateInTheFuture() {
		assertErrorCode(() -> service.getStatistics(firebaseUser, "2026-12-01", "2999-01-01"),
				ErrorCode.DATE_IN_FUTURE);
	}

	// Tình huống: reports reversed range trước future date. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void reportsReversedRangeBeforeFutureDate() {
		assertErrorCode(() -> service.getStatistics(firebaseUser, "2999-01-02", "2999-01-01"),
				ErrorCode.DATE_RANGE_REVERSED);
	}

	// Tình huống: từ chối thiếu Firebase người dùng trước any truy vấn. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void rejectsMissingFirebaseUserBeforeAnyQuery() {
		assertErrorCode(() -> service.getStatistics(null, null, null), ErrorCode.MISSING_TOKEN);

		verifyNoInteractions(userRepository, communityRepository, postRepository, puzzleRepository, submissionRepository);
	}

	// Tình huống: ignores không xác định difficulty labels và days bên ngoài the range. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void ignoresUnknownDifficultyLabelsAndDaysOutsideTheRange() {
		stubEmptyStatistics();
		when(puzzleRepository.countByDifficulty()).thenReturn(List.of(
				new Object[] { "EASY", 2L },
				new Object[] { "EXPERT", 9L }));
		when(userRepository.countDailyCreatedBetween(any(), any())).thenReturn(List.of(
				new Object[] { "2026-11-05", 7L },
				new Object[] { "2026-11-02", 3L }));

		AdminStatisticsDTO result = service.getStatistics(firebaseUser, "2026-11-01", "2026-11-03");

		// Nhãn lạ bị bỏ qua, các nhãn chuẩn vẫn giữ đủ và bằng 0 khi không có dữ liệu.
		assertThat(result.puzzles().byDifficulty()).containsExactly(
				new BreakdownItemDTO("EASY", 2L),
				new BreakdownItemDTO("MEDIUM", 0L),
				new BreakdownItemDTO("HARD", 0L));
		// Ngày 2026-11-05 nằm ngoài range nên không được đưa vào trend.
		assertThat(result.users().trend().points()).containsExactly(
				new TrendPointDTO("2026-11-01", 0L),
				new TrendPointDTO("2026-11-02", 3L),
				new TrendPointDTO("2026-11-03", 0L));
	}

	// Tình huống: reports âm thay đổi rate và rounds thành công rate. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void reportsNegativeChangeRateAndRoundsSuccessRate() {
		stubEmptyStatistics();
		Instant start = LocalDate.of(2026, 11, 1).atStartOfDay(STATISTICS_ZONE).toInstant();
		Instant endExclusive = LocalDate.of(2026, 11, 3).atStartOfDay(STATISTICS_ZONE).toInstant();
		Instant previousStart = LocalDate.of(2026, 10, 30).atStartOfDay(STATISTICS_ZONE).toInstant();
		when(userRepository.countCreatedBetween(start, endExclusive)).thenReturn(1L);
		when(userRepository.countCreatedBetween(previousStart, start)).thenReturn(4L);
		when(submissionRepository.countAllSubmissions()).thenReturn(3L);
		when(submissionRepository.countSuccessfulSubmissions()).thenReturn(1L);

		AdminStatisticsDTO result = service.getStatistics(firebaseUser, "2026-11-01", "2026-11-02");

		assertThat(result.users().trend().changeRate()).isEqualTo(-0.75);
		assertThat(result.puzzles().submissions().successRate()).isEqualTo(0.3333);
	}

	private void stubEmptyStatistics() {
		lenient().when(userRepository.count()).thenReturn(0L);
		lenient().when(userRepository.countCreatedBetween(any(), any())).thenReturn(0L);
		lenient().when(userRepository.countActive()).thenReturn(0L);
		lenient().when(userRepository.countLocked()).thenReturn(0L);
		lenient().when(communityRepository.count()).thenReturn(0L);
		lenient().when(communityRepository.countCreatedBetween(any(), any())).thenReturn(0L);
		lenient().when(communityRepository.countPublic()).thenReturn(0L);
		lenient().when(communityRepository.countPrivate()).thenReturn(0L);
		lenient().when(postRepository.countCommunityPosts()).thenReturn(0L);
		lenient().when(postRepository.countCommunityPostsCreatedBetween(any(), any())).thenReturn(0L);
		lenient().when(puzzleRepository.count()).thenReturn(0L);
		lenient().when(puzzleRepository.countCreatedBetween(any(), any())).thenReturn(0L);
		lenient().when(puzzleRepository.countByDifficulty()).thenReturn(List.of());
		lenient().when(submissionRepository.countAllSubmissions()).thenReturn(0L);
		lenient().when(submissionRepository.countSuccessfulSubmissions()).thenReturn(0L);
		lenient().when(submissionRepository.countSubmissionsBetween(any(), any())).thenReturn(0L);
		lenient().when(userRepository.countDailyCreatedBetween(any(), any())).thenReturn(List.of());
		lenient().when(communityRepository.countDailyCreatedBetween(any(), any())).thenReturn(List.of());
		lenient().when(postRepository.countDailyCommunityPostsCreatedBetween(any(), any())).thenReturn(List.of());
		lenient().when(submissionRepository.countDailySubmissionsBetween(any(), any())).thenReturn(List.of());
	}
}
