package com.devclimb.contest;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.exception.GlobalExceptionHandler;
import com.devclimb.common.security.FirebaseAuthenticationFilter;
import com.devclimb.support.TestData;

// Kiểm thử HTTP cho ContestController (LI-I-03).
@ExtendWith(MockitoExtension.class)
@Tag("controller")
class ContestControllerTest {

	@Mock
	private ContestService contestService;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new ContestController(contestService))
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	@Test
	void listContests_and_getContest_returnOk() throws Exception {
		// Kiểm tra phân trang danh sách contest và xem chi tiết contest công khai.
		ContestDTO dto = new ContestDTO(5, "Weekly 1", "desc", null, Instant.EPOCH,
				Instant.EPOCH.plusSeconds(3600), 1, "algo", null, 1L, 0L, "UPCOMING", null);
		when(contestService.listContests(1, "week", 0, 6)).thenReturn(new ContestPageDTO(List.of(dto), false));
		when(contestService.getContest(5, null)).thenReturn(dto);

		mockMvc.perform(get("/api/contests").param("communityId", "1").param("q", "week"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.contests[0].id").value(5));

		mockMvc.perform(get("/api/contests/5"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Weekly 1"));
	}

	@Test
	void createContest_returns201Or403WhenForbidden() throws Exception {
		// Tạo contest thành công trả 201; nếu không đủ quyền trong cộng đồng trả 403 COMMUNITY_FORBIDDEN.
		ContestDTO dto = new ContestDTO(6, "Weekly 2", "desc", null, Instant.EPOCH,
				Instant.EPOCH.plusSeconds(3600), 1, "algo", null, 0L, 0L, "UPCOMING", null);
		when(contestService.createContest(any(), eq(TestData.firebaseUser()))).thenReturn(dto);

		String body = """
				{
				  "communityId": 1,
				  "title": "Weekly 2",
				  "content": "Contest body",
				  "startTime": "2026-12-20T10:00:00Z",
				  "endTime": "2026-12-20T12:00:00Z",
				  "puzzleIds": [10]
				}
				""";

		mockMvc.perform(post("/api/contests")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(6));

		when(contestService.createContest(any(), eq(TestData.firebaseUser())))
				.thenThrow(new ApiException(ErrorCode.COMMUNITY_FORBIDDEN));

		mockMvc.perform(post("/api/contests")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("COMMUNITY_FORBIDDEN"));
	}

	// Giới hạn nội dung cuộc thi tối đa 5000 ký tự khớp với RichTextEditor type="puzzle".
	@Test
	void createContestRejectsContentOver5000Characters() throws Exception {
		String overLimit = "a".repeat(5001);
		String body = """
				{
				  "communityId": 1,
				  "title": "Weekly 2",
				  "content": "%s",
				  "startTime": "2026-12-20T10:00:00Z",
				  "endTime": "2026-12-20T12:00:00Z"
				}
				""".formatted(overLimit);

		mockMvc.perform(post("/api/contests")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser())
						.contentType(MediaType.APPLICATION_JSON)
						.content(body))
				.andExpect(status().isBadRequest());
	}
}
