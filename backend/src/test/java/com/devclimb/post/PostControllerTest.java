package com.devclimb.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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
 * HU-I-01: Kiểm tra lớp HTTP của PostController (status + JSON), không chạm DB.
 * Sử dụng @WebMvcTest để cắt lớp (slice test) chỉ levantar PostController,
 * PostService bị thay bằng mock, không khởi tạo toàn bộ Spring context.
 *
 * Lưu ý: Spring Boot 4.1.2 đã đổi @MockBean thành @MockitoBean
 * (org.springframework.test.context.bean.override.mockito.MockitoBean).
 * Filter xác thực Firebase được đăng ký trên /api/* nên mọi request /api/**
 * đều cần Bearer token, nếu thiếu sẽ nhận 401 MISSING_TOKEN trước khi đến controller.
 */
@WebMvcTest(PostController.class)
// Lớp này kiểm thử các kịch bản của bài viết controller bằng JUnit 5 và Mockito.
class PostControllerTest {

	private static final String TOKEN = "valid-token";
	private static final int POST_ID = 100;
	private static final int COMMUNITY_ID = 10;

	@Autowired
	private WebApplicationContext context;

	// Thay thế PostService thực bằng mock để kiểm tra lớp HTTP độc lập DB.
	@MockitoBean
	private PostService postService;

	// Thay thế FirebaseAuth bằng mock để kiểm soát xác thực (token hợp lệ/hỏng/thiếu).
	@MockitoBean
	private FirebaseAuth firebaseAuth;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() throws Exception {
		// Tạo FirebaseToken giả lập đại diện cho người dùng "Hung" đã xác thực.
		FirebaseToken token = mock(FirebaseToken.class);
		when(token.getUid()).thenReturn("firebase-1");
		when(token.getEmail()).thenReturn("hung@devclimb.dev");
		when(token.getName()).thenReturn("Hung");
		when(token.getPicture()).thenReturn(null);
		when(token.isEmailVerified()).thenReturn(true);
		when(token.getClaims()).thenReturn(Map.of());

		// Khi FirebaseAuth nhận token hợp lệ thì trả về token trên.
		when(firebaseAuth.verifyIdToken(TOKEN, true)).thenReturn(token);

		// Xây dựng MockMvc từ WebApplicationContext và gắn ApiAuthenticationFilter
		// (wrapper của FirebaseAuthenticationFilter, luôn chạy trong MockMvc vì
		// servletPath trong test là "").
		mockMvc = MockMvcBuilders.webAppContextSetup(context)
				.addFilters(new ApiAuthenticationFilter(firebaseAuth))
				.build();
	}

	// Tạo PostDTO mẫu dùng cho các test trả về thành công.
	private PostDTO dto() {
		return new PostDTO(POST_ID, COMMUNITY_ID, 1, "Hung", null, "Hello", "World", null, null, false);
	}

	// Tạo chuỗi header Authorization: Bearer <token>.
	private static String bearer() {
		return "Bearer " + TOKEN;
	}

	// Tình huống: tạo trả về được tạo và deserializes the payload. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void create_returnsCreatedAndDeserializesThePayload() throws Exception {
		// Giả lập service trả về DTO khi tạo post.
		when(postService.create(any(), eq(COMMUNITY_ID), any(CreatePostRequest.class))).thenReturn(dto());

		// Gửi POST JSON tạo post mới trong community.
		mockMvc.perform(post("/api/communities/{communityId}/posts", COMMUNITY_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"  Hello  \",\"content\":\"World\",\"attachments\":[]}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(POST_ID))
				.andExpect(jsonPath("$.title").value("Hello"));

		// Kiểm tra service được gọi với CreatePostRequest được truyền đúng giá trị (không bị trim ở controller).
		ArgumentCaptor<CreatePostRequest> request = ArgumentCaptor.forClass(CreatePostRequest.class);
		verify(postService).create(any(), eq(COMMUNITY_ID), request.capture());
		assertThat(request.getValue().title()).isEqualTo("  Hello  ");
		assertThat(request.getValue().content()).isEqualTo("World");
	}

	// Tình huống: tạo malformed JSON trả về bad yêu cầu. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void create_malformedJsonReturnsBadRequest() throws Exception {
		// Gửi JSON hỏng (thiếu dấu đóng) -> controller phải trả 400 INVALID_REQUEST
		// và không gọi service.
		mockMvc.perform(post("/api/communities/{communityId}/posts", COMMUNITY_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

		verifyNoInteractions(postService);
	}

	// Tình huống: any endpoint thiếu Bearer token trả về chưa xác thực. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void anyEndpoint_missingBearerTokenReturnsUnauthorized() throws Exception {
		// Không gửi header Authorization -> filter trả 401 MISSING_TOKEN trước khi đến controller.
		mockMvc.perform(get("/api/posts/{postId}", POST_ID))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("MISSING_TOKEN"));

		verifyNoInteractions(postService);
	}

	// Tình huống: any endpoint không hợp lệ token trả về chưa xác thực. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void anyEndpoint_invalidTokenReturnsUnauthorized() throws Exception {
		// FirebaseAuth ném exception khi verify token hỏng -> filter trả 401 INVALID_TOKEN.
		when(firebaseAuth.verifyIdToken("broken", true)).thenThrow(new IllegalArgumentException("bad token"));

		mockMvc.perform(get("/api/posts/{postId}", POST_ID)
				.header(HttpHeaders.AUTHORIZATION, "Bearer broken"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

		verifyNoInteractions(postService);
	}

	// Tình huống: lấy trả về the bài viết. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void get_returnsThePost() throws Exception {
		// Giả lập service trả về post -> controller trả 200 và JSON post.
		when(postService.get(any(), eq(POST_ID))).thenReturn(dto());

		mockMvc.perform(get("/api/posts/{postId}", POST_ID).header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(POST_ID))
				.andExpect(jsonPath("$.content").value("World"));
	}

	// Tình huống: lấy thiếu bài viết trả về không found. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void get_missingPostReturnsNotFound() throws Exception {
		// Service ném POST_NOT_FOUND -> controller tra 404.
		when(postService.get(any(), eq(POST_ID)))
				.thenThrow(new ApiException(ErrorCode.POST_NOT_FOUND));

		mockMvc.perform(get("/api/posts/{postId}", POST_ID).header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("POST_NOT_FOUND"));
	}

	// Tình huống: lấy riêng tư cộng đồng không thành viên trả về không found. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void get_privateCommunityNonMemberReturnsNotFound() throws Exception {
		// Service ném NOT_A_MEMBER (người dùng không phải thành viên cộng đồng riêng)
		// -> controller trả 404 (giấu trùng cộng đồng) thay vì 403.
		when(postService.get(any(), eq(POST_ID)))
				.thenThrow(new ApiException(ErrorCode.NOT_A_MEMBER));

		mockMvc.perform(get("/api/posts/{postId}", POST_ID).header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOT_A_MEMBER"));
	}

	// Tình huống: danh sách bảng tin passes the trước cursor và trả về the next cursor. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void listFeed_passesTheBeforeCursorAndReturnsTheNextCursor() throws Exception {
		// Giả lập service trả về trang feed kèm con trỏ trang tiếp theo.
		when(postService.listFeed(any(), eq(COMMUNITY_ID), eq(500)))
				.thenReturn(new PostPageDTO(List.of(dto()), 400));

		mockMvc.perform(get("/api/communities/{communityId}/posts", COMMUNITY_ID)
				.param("before", "500")
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.posts[0].id").value(POST_ID))
				.andExpect(jsonPath("$.nextCursor").value(400));
	}

	// Tình huống: danh sách được ghim trả về the được ghim danh sách. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void listPinned_returnsThePinnedList() throws Exception {
		// Giả lập service trả về danh sách bài ghim.
		when(postService.listPinned(any(), eq(COMMUNITY_ID))).thenReturn(List.of(dto()));

		mockMvc.perform(get("/api/communities/{communityId}/posts/pinned", COMMUNITY_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(POST_ID));
	}

	// Tình huống: cập nhật tác giả trả về the updated bài viết. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void update_authorReturnsTheUpdatedPost() throws Exception {
		// Giả lập service trả về post đã cập nhật -> controller trả 200.
		// Test này cũng bắt được câu lệnh return trong hàm update (để JaCoCo đánh dấu coverage 100%).
		when(postService.update(any(), eq(POST_ID), any(UpdatePostRequest.class))).thenReturn(dto());

		mockMvc.perform(put("/api/posts/{postId}", POST_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"Hello\",\"content\":\"World\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(POST_ID));

		verify(postService).update(any(), eq(POST_ID), any(UpdatePostRequest.class));
	}

	// Tình huống: cập nhật không tác giả trả về bị cấm. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void update_nonAuthorReturnsForbidden() throws Exception {
		// Service ném POST_FORBIDDEN (người dùng không phải tác giả) -> controller trả 403.
		when(postService.update(any(), eq(POST_ID), any(UpdatePostRequest.class)))
				.thenThrow(new ApiException(ErrorCode.POST_FORBIDDEN));

		mockMvc.perform(put("/api/posts/{postId}", POST_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer())
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"title\":\"T\",\"content\":\"B\"}"))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("POST_FORBIDDEN"));
	}

	// Tình huống: ghim và bỏ ghim call thiết lập được ghim có the right flag. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void pinAndUnpin_callSetPinnedWithTheRightFlag() throws Exception {
		// Ghim (true) và bỏ ghim (false) -> service được gọi với cờ đúng.
		when(postService.setPinned(any(), eq(POST_ID), eq(true))).thenReturn(dto());
		when(postService.setPinned(any(), eq(POST_ID), eq(false))).thenReturn(dto());

		mockMvc.perform(put("/api/posts/{postId}/pin", POST_ID).header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk());
		mockMvc.perform(delete("/api/posts/{postId}/pin", POST_ID).header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk());

		verify(postService).setPinned(any(), eq(POST_ID), eq(true));
		verify(postService).setPinned(any(), eq(POST_ID), eq(false));
	}

	// Tình huống: xoá trả về không nội dung. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void delete_returnsNoContent() throws Exception {
		// Xóa bài thành công -> controller trả 204 No Content.
		mockMvc.perform(delete("/api/posts/{postId}", POST_ID).header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isNoContent());

		verify(postService).delete(any(), eq(POST_ID));
	}

	// Tình huống: xoá dịch vụ thất bại keeps the lỗi trạng thái. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh hành vi mong đợi của test.
	@Test
	void delete_serviceFailureKeepsTheErrorStatus() throws Exception {
		// Service ném PERMISSION_DENIED khi xóa -> controller giữ status 403.
		doThrow(new ApiException(ErrorCode.PERMISSION_DENIED)).when(postService).delete(any(), eq(POST_ID));

		mockMvc.perform(delete("/api/posts/{postId}", POST_ID).header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
	}
}
