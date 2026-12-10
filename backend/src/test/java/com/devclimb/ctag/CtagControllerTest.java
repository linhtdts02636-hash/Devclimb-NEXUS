package com.devclimb.ctag;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.support.ApiAuthenticationFilter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;

/**
 * HU-I-03: Kiểm tra lớp HTTP của CtagController (lấy danh mục ctag, cập nhật
 * tag cộng đồng, sai quyền trả 403). Sử dụng @WebMvcTest cắt lớp,
 * CtagService bị thay bằng mock, không chạm DB.
 *
 * Lưu ý: Spring Boot 4.1.2 dùng @MockitoBean. Filter xác thực Firebase được
 * gán luôn chạy trong MockMvc (ApiAuthenticationFilter).
 */
@WebMvcTest(CtagController.class)
// Lớp này kiểm thử các kịch bản của ctag controller bằng JUnit 5 và Mockito.
class CtagControllerTest {

	private static final String TOKEN = "valid-token";
	private static final String COMMUNITY_NAME = "devclimb";

	@Autowired
	private WebApplicationContext context;

	// Thay thế CtagService thực bằng mock.
	@MockitoBean
	private CtagService ctagService;

	// Thay thế FirebaseAuth bằng mock để kiểm soát xác thực token.
	@MockitoBean
	private FirebaseAuth firebaseAuth;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() throws Exception {
		// Tạo FirebaseToken giả lập người dùng "Hung".
		FirebaseToken token = mock(FirebaseToken.class);
		when(token.getUid()).thenReturn("firebase-1");
		when(token.getEmail()).thenReturn("hung@devclimb.dev");
		when(token.getName()).thenReturn("Hung");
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

	// Tình huống: danh sách tags passes the tìm kiếm term và trả về the catalogue. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void listTags_passesTheSearchTermAndReturnsTheCatalogue() throws Exception {
		// Giả lập service trả về danh mục tag theo từ khóa tìm kiếm.
		when(ctagService.listTags(" java ")).thenReturn(List.of(new CtagDTO(1, "java", 4)));

		// Gửi GET /api/community-tags?search= java  (khoảng trắng giữ nguyên,
		// controller truyền nguyên chuỗi xuống service, service mới chuẩn hóa).
		mockMvc.perform(get("/api/community-tags")
				.param("search", " java ")
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].name").value("java"))
				.andExpect(jsonPath("$[0].communityCount").value(4));

		verify(ctagService).listTags(eq(" java "));
	}

	// Tình huống: danh sách tags không có tìm kiếm gửi null. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void listTags_withoutSearchSendsNull() throws Exception {
		// Không gửi tham số search -> service nhận null.
		when(ctagService.listTags(null)).thenReturn(List.of());

		mockMvc.perform(get("/api/community-tags").header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$").isArray())
				.andExpect(jsonPath("$").isEmpty());

		verify(ctagService).listTags(null);
	}

	// Tình huống: danh sách cộng đồng tags trả về the tags của the cộng đồng. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void listCommunityTags_returnsTheTagsOfTheCommunity() throws Exception {
		// Giả lập service trả về tags của cộng đồng "devclimb".
		when(ctagService.listCommunityTags(any(), eq(COMMUNITY_NAME)))
				.thenReturn(List.of(new CtagDTO(2, "spring", 1)));

		mockMvc.perform(get("/api/communities/{name}/tags", COMMUNITY_NAME)
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].name").value("spring"));
	}

	// Tình huống: danh sách cộng đồng tags riêng tư cộng đồng trả về không found cho outsider. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void listCommunityTags_privateCommunityReturnsNotFoundForOutsider() throws Exception {
		// Người dùng không phải thành viên cộng đồng riêng -> service ném
		// COMMUNITY_NOT_FOUND -> controller trả 404 (giấu trùng cộng đồng).
		when(ctagService.listCommunityTags(any(), eq(COMMUNITY_NAME)))
				.thenThrow(new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));

		mockMvc.perform(get("/api/communities/{name}/tags", COMMUNITY_NAME)
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("COMMUNITY_NOT_FOUND"));
	}

	// Tình huống: cập nhật cộng đồng tags trả về the stored tags. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void updateCommunityTags_returnsTheStoredTags() throws Exception {
		// Cập nhật tags cộng đồng -> service trả về danh sách tags đã lưu.
		when(ctagService.updateCommunityTags(any(), eq(COMMUNITY_NAME), any(UpdateCommunityTagsRequest.class)))
				.thenReturn(List.of(new CtagDTO(1, "java", 2), new CtagDTO(3, "backend", 0)));

		mockMvc.perform(put("/api/communities/{name}/tags", COMMUNITY_NAME)
				.header(HttpHeaders.AUTHORIZATION, bearer())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"tags\":[\"Java\",\"backend\"]}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].name").value("java"))
				.andExpect(jsonPath("$[1].communityCount").value(0));
	}

	// Tình huống: cập nhật cộng đồng tags không chủ sở hữu trả về bị cấm. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void updateCommunityTags_nonOwnerReturnsForbidden() throws Exception {
		// Người dùng không phải chủ sở hữu cộng đồng -> service ném COMMUNITY_FORBIDDEN
		// -> controller trả 403.
		when(ctagService.updateCommunityTags(any(), eq(COMMUNITY_NAME), any(UpdateCommunityTagsRequest.class)))
				.thenThrow(new ApiException(ErrorCode.COMMUNITY_FORBIDDEN));

		mockMvc.perform(put("/api/communities/{name}/tags", COMMUNITY_NAME)
				.header(HttpHeaders.AUTHORIZATION, bearer())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"tags\":[\"java\"]}"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("COMMUNITY_FORBIDDEN"));
	}

	// Tình huống: không có token trả về chưa xác thực và never calls the dịch vụ. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void withoutToken_returnsUnauthorizedAndNeverCallsTheService() throws Exception {
		// Không gửi Bearer token -> filter trả 401 MISSING_TOKEN, service không được gọi.
		mockMvc.perform(get("/api/community-tags"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("MISSING_TOKEN"));

		verifyNoInteractions(ctagService);
	}
}
