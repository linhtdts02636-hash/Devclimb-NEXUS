package com.devclimb.statistics;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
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

		return new AdminStatisticsDTO(
				new RangeDTO(range.from().toString(), range.to().toString(), STATISTICS_ZONE.getId()),
				buildUsers(rangeStart, rangeEndExclusive),
				buildCommunities(rangeStart, rangeEndExclusive),
				buildPosts(rangeStart, rangeEndExclusive),
				buildPuzzles(rangeStart, rangeEndExclusive));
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
		boolean hasFrom = from != null;
		boolean hasTo = to != null;
		if (hasFrom != hasTo) {
			throw new ApiException(ErrorCode.INCOMPLETE_DATE_RANGE);
		}
		if (!hasFrom) {
			// Tính theo ngày của Việt Nam, không theo múi giờ mặc định của JVM.
			LocalDate today = LocalDate.now(STATISTICS_ZONE);
			return new DateRange(today.minusDays(DEFAULT_RANGE_DAYS - 1L), today);
		}

		LocalDate parsedFrom = parseDate(from);
		LocalDate parsedTo = parseDate(to);
		if (parsedFrom.isAfter(parsedTo)) {
			throw new ApiException(ErrorCode.INVALID_DATE_RANGE);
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

	// User: tổng all-time, active/locked all-time và số tài khoản mới trong range.
	private UsersDTO buildUsers(Instant from, Instant to) {
		return new UsersDTO(
				userRepository.count(),
				userRepository.countCreatedBetween(from, to),
				userRepository.countActive(),
				userRepository.countLocked());
	}

	// Community: tổng all-time, số mới trong range và breakdown visibility all-time.
	private CommunitiesDTO buildCommunities(Instant from, Instant to) {
		Map<String, Long> visibility = createZeroedCounts(VISIBILITY_LABELS);
		visibility.put("PUBLIC", communityRepository.countPublic());
		visibility.put("PRIVATE", communityRepository.countPrivate());
		return new CommunitiesDTO(
				communityRepository.count(),
				communityRepository.countCreatedBetween(from, to),
				toBreakdown(visibility));
	}

	// Chỉ đếm bài top-level trong community; comment và thảo luận puzzle không tính.
	private PostsDTO buildPosts(Instant from, Instant to) {
		return new PostsDTO(
				postRepository.countCommunityPosts(),
				postRepository.countCommunityPostsCreatedBetween(from, to));
	}

	// Puzzle: tổng all-time, số mới trong range, breakdown độ khó và submission all-time.
	private PuzzlesDTO buildPuzzles(Instant from, Instant to) {
		Map<String, Long> difficulty = createZeroedCounts(DIFFICULTY_LABELS);
		for (Object[] row : puzzleRepository.countByDifficulty()) {
			String label = String.valueOf(row[0]);
			if (difficulty.containsKey(label)) {
				difficulty.put(label, ((Number) row[1]).longValue());
			}
		}
		return new PuzzlesDTO(
				puzzleRepository.count(),
				puzzleRepository.countCreatedBetween(from, to),
				toBreakdown(difficulty),
				buildSubmissions());
	}

	// Submissions luôn là all-time, không phụ thuộc date filter.
	private SubmissionsDTO buildSubmissions() {
		long total = submissionRepository.countAllSubmissions();
		long successful = submissionRepository.countSuccessfulSubmissions();
		return new SubmissionsDTO(total, successful, calculateSuccessRate(successful, total));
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
}
