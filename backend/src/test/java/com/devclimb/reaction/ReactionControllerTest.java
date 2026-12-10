	package com.devclimb.reaction;

	import static org.mockito.ArgumentMatchers.any;
	import static org.mockito.ArgumentMatchers.eq;
	import static org.mockito.Mockito.doThrow;
	import static org.mockito.Mockito.mock;
	import static org.mockito.Mockito.verify;
	import static org.mockito.Mockito.verifyNoInteractions;
	import static org.mockito.Mockito.when;
	import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
	import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
	import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
	import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
	 * HU-I-02: Kiểm tra lớp HTTP của ReactionController (PUT/DELETE reaction trả về
	 * summary mới nhất, thiếu token trả 401). Sử dụng @WebMvcTest cắt lớp,
	 * ReactionService bị thay bằng mock, không chạm DB.
	 *
	 * Lưu ý: Spring Boot 4.1.2 dùng @MockitoBean thay vì @MockBean.
	 * Filter xác thực Firebase được gán luôn chạy trong MockMvc (ApiAuthenticationFilter)
	 * để kiểm tra được 401 MISSING_TOKEN.
	 */
	@WebMvcTest(ReactionController.class)
	// Lớp này kiểm thử các kịch bản của reaction controller bằng JUnit 5 và Mockito.
	class ReactionControllerTest {

		private static final String TOKEN = "valid-token";
		private static final int POST_ID = 10;

		@Autowired
		private WebApplicationContext context;

		// Thay thế ReactionService thực bằng mock.
		@MockitoBean
		private ReactionService reactionService;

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

		// Tình huống: thiết lập reaction trả về the fresh tổng hợp. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
		@Test
		void setReaction_returnsTheFreshSummary() throws Exception {
			// Giả lập service trả về reaction summary mới nhất sau khi upvote.
			when(reactionService.setReaction(any(), eq(POST_ID), any(SetReactionRequest.class)))
					.thenReturn(new ReactionSummaryDTO(3, 1, ReactionType.LIKE));

			mockMvc.perform(put("/api/posts/{postId}/reaction", POST_ID)
					.header(HttpHeaders.AUTHORIZATION, bearer())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"type\":\"LIKE\"}"))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.upvotes").value(3))
					.andExpect(jsonPath("$.downvotes").value(1))
					.andExpect(jsonPath("$.myReaction").value("LIKE"));
		}

		// Tình huống: thiết lập reaction không xác định loại trả về bad yêu cầu. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
		@Test
		void setReaction_unknownTypeReturnsBadRequest() throws Exception {
			// Gửi reaction type không hợp lệ ("LOVE") -> validation trả 400 INVALID_REQUEST
			// trước khi gọi service.
			mockMvc.perform(put("/api/posts/{postId}/reaction", POST_ID)
					.header(HttpHeaders.AUTHORIZATION, bearer())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"type\":\"LOVE\"}"))
					.andExpect(status().isBadRequest())
					.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

			verifyNoInteractions(reactionService);
		}

		// Tình huống: thiết lập reaction trên phản hồi bài viết trả về không found. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
		@Test
		void setReaction_onReplyPostReturnsNotFound() throws Exception {
			// Service ném POST_NOT_FOUND -> controller trả 404.
			when(reactionService.setReaction(any(), eq(POST_ID), any(SetReactionRequest.class)))
					.thenThrow(new ApiException(ErrorCode.POST_NOT_FOUND));

			mockMvc.perform(put("/api/posts/{postId}/reaction", POST_ID)
					.header(HttpHeaders.AUTHORIZATION, bearer())
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"type\":\"LIKE\"}"))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
		}

		// Tình huống: xoá reaction trả về the tổng hợp không có my reaction. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
		@Test
		void removeReaction_returnsTheSummaryWithoutMyReaction() throws Exception {
			// Xóa reaction -> service trả về summary không có myReaction (null).
			when(reactionService.removeReaction(any(), eq(POST_ID)))
					.thenReturn(new ReactionSummaryDTO(2, 0, null));

			mockMvc.perform(delete("/api/posts/{postId}/reaction", POST_ID)
					.header(HttpHeaders.AUTHORIZATION, bearer()))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.upvotes").value(2))
					.andExpect(jsonPath("$.myReaction").value(org.hamcrest.Matchers.nullValue()));
		}

		// Tình huống: xoá reaction dịch vụ thất bại keeps the trạng thái. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
		@Test
		void removeReaction_serviceFailureKeepsTheStatus() throws Exception {
			// Service ném POST_NOT_FOUND khi xóa -> controller giữ status 404.
			doThrow(new ApiException(ErrorCode.POST_NOT_FOUND)).when(reactionService).removeReaction(any(), eq(POST_ID));

			mockMvc.perform(delete("/api/posts/{postId}/reaction", POST_ID)
					.header(HttpHeaders.AUTHORIZATION, bearer()))
					.andExpect(status().isNotFound())
					.andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
		}

		// Tình huống: không có token trả về chưa xác thực và never calls the dịch vụ. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
		@Test
		void withoutToken_returnsUnauthorizedAndNeverCallsTheService() throws Exception {
			// Không gửi Bearer token -> filter trả 401 MISSING_TOKEN, service không được gọi.
			mockMvc.perform(put("/api/posts/{postId}/reaction", POST_ID)
					.contentType(MediaType.APPLICATION_JSON)
					.content("{\"type\":\"LIKE\"}"))
					.andExpect(status().isUnauthorized())
					.andExpect(jsonPath("$.code").value("MISSING_TOKEN"));

			verify(reactionService, org.mockito.Mockito.never()).setReaction(any(), any(), any());
		}
	}
