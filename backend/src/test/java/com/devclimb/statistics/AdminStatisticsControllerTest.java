package com.devclimb.statistics;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.support.ApiAuthenticationFilter;
import com.devclimb.statistics.AdminStatisticsDTO.BreakdownItemDTO;
import com.devclimb.statistics.AdminStatisticsDTO.CommunitiesDTO;
import com.devclimb.statistics.AdminStatisticsDTO.PostsDTO;
import com.devclimb.statistics.AdminStatisticsDTO.PuzzlesDTO;
import com.devclimb.statistics.AdminStatisticsDTO.RangeDTO;
import com.devclimb.statistics.AdminStatisticsDTO.SubmissionsDTO;
import com.devclimb.statistics.AdminStatisticsDTO.TrendDTO;
import com.devclimb.statistics.AdminStatisticsDTO.TrendPointDTO;
import com.devclimb.statistics.AdminStatisticsDTO.UsersDTO;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;

/**
 * HU-I-04: Kiểm tra lớp HTTP của AdminStatisticsController (admin xem được
 * dashboard, người thường bị 403, tham số ngày sai định dạng trả 400).
 * Sử dụng @WebMvcTest cắt lớp, AdminStatisticsService bị thay bằng mock,
 * không chạm DB.
 *
 * Lưu ý: Spring Boot 4.1.2 dùng @MockitoBean. Filter xác thực Firebase được
 * gán luôn chạy trong MockMvc (ApiAuthenticationFilter).
 */
@WebMvcTest(AdminStatisticsController.class)
// Lớp này kiểm thử các kịch bản của quản trị thống kê controller bằng JUnit 5 và Mockito.
class AdminStatisticsControllerTest {

	private static final String TOKEN = "valid-token";
	private static final String FROM = "2026-11-01";
	private static final String TO = "2026-11-02";

	@Autowired
	private WebApplicationContext context;

	// Thay thế AdminStatisticsService thực bằng mock.
	@MockitoBean
	private AdminStatisticsService adminStatisticsService;

	// Thay thế FirebaseAuth bằng mock để kiểm soát xác thực token.
	@MockitoBean
	private FirebaseAuth firebaseAuth;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() throws Exception {
		// Tạo FirebaseToken giả lập người dùng "Admin" (platform admin).
		FirebaseToken token = mock(FirebaseToken.class);
		when(token.getUid()).thenReturn("firebase-1");
		when(token.getEmail()).thenReturn("admin@devclimb.dev");
		when(token.getName()).thenReturn("Admin");
		when(token.getPicture()).thenReturn(null);
		when(token.isEmailVerified()).thenReturn(true);
		when(token.getClaims()).thenReturn(Map.of());

		// Token hợp lệ xác thực thành công.
		when(firebaseAuth.verifyIdToken(TOKEN, true)).thenReturn(token);

		mockMvc = MockMvcBuilders.webAppContextSetup(context)
				.addFilters(new ApiAuthenticationFilter(firebaseAuth))
				.build();
	}

	private static String bearer() {
		return "Bearer " + TOKEN;
	}

	// Tạo payload thống kê mẫu dùng cho các test trả về thành công.
	private AdminStatisticsDTO statistics() {
		TrendDTO trend = new TrendDTO(0L, null,
				List.of(new TrendPointDTO("2026-11-01", 1L), new TrendPointDTO("2026-11-02", 0L)));
		return new AdminStatisticsDTO(
				new RangeDTO(FROM, TO, "Asia/Ho_Chi_Minh"),
				new UsersDTO(10L, 1L, 8L, 1L, trend),
				new CommunitiesDTO(3L, 1L, List.of(new BreakdownItemDTO("PUBLIC", 2L)), trend),
				new PostsDTO(5L, 2L, trend),
				new PuzzlesDTO(4L, 1L, List.of(new BreakdownItemDTO("EASY", 1L)),
						new SubmissionsDTO(9L, 4L, 0.4444, 3L, trend)));
	}

	// Tình huống: lấy thống kê trả về the dashboard payload. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void getStatistics_returnsTheDashboardPayload() throws Exception {
		// Giả lập service trả về dashboard統計 -> controller trả 200 và JSON đầy đủ.
		when(adminStatisticsService.getStatistics(any(), eq(FROM), eq(TO))).thenReturn(statistics());

		mockMvc.perform(get("/api/admin/statistics")
				.param("from", FROM)
				.param("to", TO)
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.range.from").value(FROM))
				.andExpect(jsonPath("$.users.total").value(10))
				.andExpect(jsonPath("$.users.trend.points[0].count").value(1))
				.andExpect(jsonPath("$.communities.byVisibility[0].label").value("PUBLIC"))
				.andExpect(jsonPath("$.puzzles.submissions.successRate").value(0.4444));

		verify(adminStatisticsService).getStatistics(any(), eq(FROM), eq(TO));
	}

	// Tình huống: lấy thống kê không có date params passes nulls. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void getStatistics_withoutDateParamsPassesNulls() throws Exception {
		// Không gửi tham số from/to -> service nhận null, vẫn trả 200.
		when(adminStatisticsService.getStatistics(any(), eq(null), eq(null))).thenReturn(statistics());

		mockMvc.perform(get("/api/admin/statistics").header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk());

		verify(adminStatisticsService).getStatistics(any(), eq(null), eq(null));
	}

	// Tình huống: lấy thống kê không quản trị trả về bị cấm. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void getStatistics_nonAdminReturnsForbidden() throws Exception {
		// Người dùng không phải admin -> service ném ADMIN_ACCESS_DENIED
		// -> controller trả 403.
		when(adminStatisticsService.getStatistics(any(), any(), any()))
				.thenThrow(new ApiException(ErrorCode.ADMIN_ACCESS_DENIED));

		mockMvc.perform(get("/api/admin/statistics").header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ADMIN_ACCESS_DENIED"));
	}

	// Tình huống: lấy thống kê bad date format trả về bad yêu cầu. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void getStatistics_badDateFormatReturnsBadRequest() throws Exception {
		// Gửi ngày sai định dạng ("2026-13-99") -> service ném INVALID_REQUEST
		// -> controller trả 400.
		when(adminStatisticsService.getStatistics(any(), eq("2026-13-99"), eq(TO)))
				.thenThrow(new ApiException(ErrorCode.INVALID_REQUEST));

		mockMvc.perform(get("/api/admin/statistics")
				.param("from", "2026-13-99")
				.param("to", TO)
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
	}

	// Tình huống: không có token trả về chưa xác thực và never calls the dịch vụ. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void withoutToken_returnsUnauthorizedAndNeverCallsTheService() throws Exception {
		// Không gửi Bearer token -> filter trả 401 MISSING_TOKEN, service không được gọi.
		mockMvc.perform(get("/api/admin/statistics"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("MISSING_TOKEN"));

		verifyNoInteractions(adminStatisticsService);
	}
}
