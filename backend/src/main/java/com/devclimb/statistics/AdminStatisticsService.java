package com.devclimb.statistics;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.CommunityRepository;
import com.devclimb.post.PostRepository;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.statistics.AdminStatisticsDTO.BreakdownItemDTO;
import com.devclimb.statistics.AdminStatisticsDTO.CommunitiesDTO;
import com.devclimb.statistics.AdminStatisticsDTO.PostsDTO;
import com.devclimb.statistics.AdminStatisticsDTO.PuzzlesDTO;
import com.devclimb.statistics.AdminStatisticsDTO.RangeDTO;
import com.devclimb.statistics.AdminStatisticsDTO.SubmissionsDTO;
import com.devclimb.statistics.AdminStatisticsDTO.TrendDTO;
import com.devclimb.statistics.AdminStatisticsDTO.TrendPointDTO;
import com.devclimb.statistics.AdminStatisticsDTO.UsersDTO;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

@Service
public class AdminStatisticsService {

	// Dashboard dùng chung một múi giờ để "hôm nay" và khoảng ngày không lệch giữa server và client.
	private static final ZoneId STATISTICS_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ISO_LOCAL_DATE;
	private static final int DEFAULT_RANGE_DAYS = 30;
	private static final double SUCCESS_RATE_SCALE = 10_000.0;
	private static final List<String> VISIBILITY_LABELS = List.of("PUBLIC", "PRIVATE");
	private static final List<String> DIFFICULTY_LABELS = List.of("EASY", "MEDIUM", "HARD");

	private final UserRepository userRepository;
	private final CommunityRepository communityRepository;
	private final PostRepository postRepository;
	private final PuzzleRepository puzzleRepository;
	private final SubmissionRepository submissionRepository;
	private final AuthenticationService authenticationService;

	public AdminStatisticsService(
			UserRepository userRepository,
			CommunityRepository communityRepository,
			PostRepository postRepository,
			PuzzleRepository puzzleRepository,
			SubmissionRepository submissionRepository,
			AuthenticationService authenticationService) {
		this.userRepository = userRepository;
		this.communityRepository = communityRepository;
		this.postRepository = postRepository;
		this.puzzleRepository = puzzleRepository;
		this.submissionRepository = submissionRepository;
		this.authenticationService = authenticationService;
	}

	// Chỉ đọc dữ liệu: dashboard không thay đổi bất kỳ bảng nào.
	@Transactional(readOnly = true)
	public AdminStatisticsDTO getStatistics(AuthenticatedFirebaseUser firebaseUser, String from, String to) {
		// Kiểm tra quyền trước khi chạy bất kỳ query thống kê nào.
		requirePlatformAdmin(firebaseUser);

		DateRange range = resolveRange(from, to);
		Instant rangeStart = range.from().atStartOfDay(STATISTICS_ZONE).toInstant();
		// to là ngày đầy đủ: lấy đến 00:00 của ngày tiếp theo, không dùng 23:59:59.
		Instant rangeEndExclusive = range.to().plusDays(1).atStartOfDay(STATISTICS_ZONE).toInstant();

		// Kỳ trước có cùng số ngày và nằm ngay trước from, dùng để tính % thay đổi.
		long rangeDays = ChronoUnit.DAYS.between(range.from(), range.to()) + 1;
		Instant previousStart = range.from().minusDays(rangeDays).atStartOfDay(STATISTICS_ZONE).toInstant();
		RangeBounds bounds = new RangeBounds(range, rangeStart, rangeEndExclusive, previousStart);

		return new AdminStatisticsDTO(
				new RangeDTO(range.from().toString(), range.to().toString(), STATISTICS_ZONE.getId()),
				buildUsers(bounds),
				buildCommunities(bounds),
				buildPosts(bounds),
				buildPuzzles(bounds));
	}

	// Filter Firebase đã xác thực token; ở đây kiểm tra thêm quyền PLATFORM_ADMIN qua cột user_isadmin.
	private void requirePlatformAdmin(AuthenticatedFirebaseUser firebaseUser) {
		if (firebaseUser == null) {
			throw new ApiException(ErrorCode.MISSING_TOKEN);
		}
		User currentUser = authenticationService.findCurrentUser(firebaseUser);
		// Non-admin nhận 403 và không được chạm vào dữ liệu thống kê.
		if (!currentUser.isAdmin()) {
			throw new ApiException(ErrorCode.ADMIN_ACCESS_DENIED);
		}
	}

	// Không truyền ngày nào thì dùng 30 ngày gần nhất; truyền thiếu một đầu là lỗi để tránh range ngoài ý muốn.
	private DateRange resolveRange(String from, String to) {
		// Nếu chỉ truyền một trong hai ngày from hoặc to thì báo lỗi.
		if ((from == null) != (to == null)) {
			throw new ApiException(ErrorCode.INCOMPLETE_DATE_RANGE);
		}

		// Lấy ngày hiện tại theo múi giờ Việt Nam.
		LocalDate today = LocalDate.now(STATISTICS_ZONE);

		// Nếu không truyền ngày thì mặc định lấy 30 ngày gần nhất.
		if (from == null) {
			return new DateRange(today.minusDays(DEFAULT_RANGE_DAYS - 1L), today);
		}

		// Chuyển chuỗi ngày thành LocalDate để kiểm tra.
		LocalDate parsedFrom = parseDate(from);
		LocalDate parsedTo = parseDate(to);

		// Hai lỗi dùng mã riêng để client biết nên sửa ô from hay ô to.
		if (parsedFrom.isAfter(parsedTo)) {
			throw new ApiException(ErrorCode.DATE_RANGE_REVERSED);
		}
		if (parsedTo.isAfter(today)) {
			throw new ApiException(ErrorCode.DATE_IN_FUTURE);
		}

		return new DateRange(parsedFrom, parsedTo);
	}

	// DateTimeFormatter.ISO_LOCAL_DATE yêu cầu đúng định dạng yyyy-MM-dd.
	private LocalDate parseDate(String value) {
		try {
			return LocalDate.parse(value, DATE_FORMAT);
		} catch (DateTimeParseException exception) {
			throw new ApiException(ErrorCode.INVALID_DATE_FORMAT);
		}
	}

	// User: tổng all-time, active/locked all-time, số mới và trend theo ngày trong range.
	private UsersDTO buildUsers(RangeBounds bounds) {
		long current = userRepository.countCreatedBetween(bounds.start(), bounds.endExclusive());
		long previous = userRepository.countCreatedBetween(bounds.previousStart(), bounds.start());
		List<Object[]> dailyRows = userRepository.countDailyCreatedBetween(
				bounds.range().from().toString(),
				bounds.range().to().plusDays(1).toString());
		return new UsersDTO(
				userRepository.count(),
				current,
				userRepository.countActive(),
				userRepository.countLocked(),
				buildTrend(bounds.range(), current, previous, dailyRows));
	}

	// Community: tổng all-time, số mới, breakdown visibility all-time và trend theo ngày.
	private CommunitiesDTO buildCommunities(RangeBounds bounds) {
		Map<String, Long> visibility = createZeroedCounts(VISIBILITY_LABELS);
		visibility.put("PUBLIC", communityRepository.countPublic());
		visibility.put("PRIVATE", communityRepository.countPrivate());
		long current = communityRepository.countCreatedBetween(bounds.start(), bounds.endExclusive());
		long previous = communityRepository.countCreatedBetween(bounds.previousStart(), bounds.start());
		List<Object[]> dailyRows = communityRepository.countDailyCreatedBetween(
				bounds.range().from().toString(),
				bounds.range().to().plusDays(1).toString());
		return new CommunitiesDTO(
				communityRepository.count(),
				current,
				toBreakdown(visibility),
				buildTrend(bounds.range(), current, previous, dailyRows));
	}

	// Chỉ đếm bài top-level trong community; comment và thảo luận puzzle không tính.
	private PostsDTO buildPosts(RangeBounds bounds) {
		long current = postRepository.countCommunityPostsCreatedBetween(bounds.start(), bounds.endExclusive());
		long previous = postRepository.countCommunityPostsCreatedBetween(bounds.previousStart(), bounds.start());
		List<Object[]> dailyRows = postRepository.countDailyCommunityPostsCreatedBetween(
				bounds.range().from().toString(),
				bounds.range().to().plusDays(1).toString());
		return new PostsDTO(
				postRepository.countCommunityPosts(),
				current,
				buildTrend(bounds.range(), current, previous, dailyRows));
	}

	// Puzzle: tổng all-time, số mới trong range, breakdown độ khó và submission.
	private PuzzlesDTO buildPuzzles(RangeBounds bounds) {
		Map<String, Long> difficulty = createZeroedCounts(DIFFICULTY_LABELS);
		for (Object[] row : puzzleRepository.countByDifficulty()) {
			String label = String.valueOf(row[0]);
			if (difficulty.containsKey(label)) {
				difficulty.put(label, ((Number) row[1]).longValue());
			}
		}
		return new PuzzlesDTO(
				puzzleRepository.count(),
				puzzleRepository.countCreatedBetween(bounds.start(), bounds.endExclusive()),
				toBreakdown(difficulty),
				buildSubmissions(bounds));
	}

	// Submissions: total/successful all-time; newInRange và trend theo ngày trong range.
	private SubmissionsDTO buildSubmissions(RangeBounds bounds) {
		long total = submissionRepository.countAllSubmissions();
		long successful = submissionRepository.countSuccessfulSubmissions();
		long current = submissionRepository.countSubmissionsBetween(bounds.start(), bounds.endExclusive());
		long previous = submissionRepository.countSubmissionsBetween(bounds.previousStart(), bounds.start());
		List<Object[]> dailyRows = submissionRepository.countDailySubmissionsBetween(
				bounds.range().from().toString(),
				bounds.range().to().plusDays(1).toString());
		return new SubmissionsDTO(
				total,
				successful,
				calculateSuccessRate(successful, total),
				current,
				buildTrend(bounds.range(), current, previous, dailyRows));
	}

	// Điền đủ mọi ngày trong range để chart/sparkline không bị thiếu điểm khi ngày đó không có dữ liệu.
	private TrendDTO buildTrend(DateRange range, long current, long previous, List<Object[]> dailyRows) {
		Map<LocalDate, Long> counts = new LinkedHashMap<>();
		for (LocalDate day = range.from(); !day.isAfter(range.to()); day = day.plusDays(1)) {
			counts.put(day, 0L);
		}
		for (Object[] row : dailyRows) {
			LocalDate day = LocalDate.parse(String.valueOf(row[0]));
			if (counts.containsKey(day)) {
				counts.put(day, ((Number) row[1]).longValue());
			}
		}
		List<TrendPointDTO> points = counts.entrySet().stream()
				.map(entry -> new TrendPointDTO(entry.getKey().toString(), entry.getValue()))
				.toList();
		return new TrendDTO(previous, calculateChangeRate(current, previous), points);
	}

	// Tỉ lệ thay đổi 0..1; null khi kỳ trước bằng 0 để frontend hiển thị "New" hoặc "—".
	private Double calculateChangeRate(long current, long previous) {
		if (previous == 0) {
			return null;
		}
		return Math.round(((current - previous) / (double) previous) * SUCCESS_RATE_SCALE) / SUCCESS_RATE_SCALE;
	}

	// Trả về 0..1 và làm tròn 4 chữ số thập phân; frontend nhân 100 để hiển thị phần trăm.
	private double calculateSuccessRate(long successful, long total) {
		if (total == 0) {
			return 0.0;
		}
		return Math.round((successful / (double) total) * SUCCESS_RATE_SCALE) / SUCCESS_RATE_SCALE;
	}

	// Luôn trả đủ label với count = 0 để biểu đồ và legend ổn định khi chưa có dữ liệu.
	private Map<String, Long> createZeroedCounts(List<String> labels) {
		Map<String, Long> counts = new LinkedHashMap<>();
		for (String label : labels) {
			counts.put(label, 0L);
		}
		return counts;
	}

	private List<BreakdownItemDTO> toBreakdown(Map<String, Long> counts) {
		return counts.entrySet().stream()
				.map(entry -> new BreakdownItemDTO(entry.getKey(), entry.getValue()))
				.toList();
	}

	// Cặp ngày đã validate; tách record để tránh truyền hai tham số rời.
	private record DateRange(LocalDate from, LocalDate to) {
	}

	// Gom các mốc Instant đã quy đổi để các builder không phải tự tính lại.
	private record RangeBounds(DateRange range, Instant start, Instant endExclusive, Instant previousStart) {
	}
}
