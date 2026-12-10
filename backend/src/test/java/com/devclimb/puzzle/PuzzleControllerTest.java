package com.devclimb.puzzle;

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
import com.devclimb.post.PostService;
import com.devclimb.submission.SubmissionService;
import com.devclimb.support.TestData;

// Kiểm thử HTTP cho PuzzleController (LI-I-03).
@ExtendWith(MockitoExtension.class)
@Tag("controller")
class PuzzleControllerTest {

	@Mock
	private PuzzleService puzzleService;
	@Mock
	private PostService postService;
	@Mock
	private SubmissionService submissionService;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new PuzzleController(puzzleService, postService, submissionService))
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	@Test
	void findPuzzles_and_findPuzzle_returnOkOr404() throws Exception {
		// Kiểm tra tìm kiếm/xem chi tiết puzzle trả HTTP 200 và lỗi không tìm thấy trả HTTP 404.
		PuzzleDTO dto = new PuzzleDTO(10, "Two Sum", "Find pair", PuzzleDifficulty.EASY, 1, "algo", null, 2, "u2",
				Instant.EPOCH, List.of(), List.of("arrays"));
		when(puzzleService.findPuzzles("two", "EASY", 0, 10)).thenReturn(List.of(dto));
		when(puzzleService.findPuzzle(10)).thenReturn(dto);
		when(puzzleService.findPuzzle(999)).thenThrow(new ApiException(ErrorCode.PUZZLE_NOT_FOUND));

		mockMvc.perform(get("/api/puzzles").param("q", "two").param("difficulty", "EASY"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(10))
				.andExpect(jsonPath("$[0].title").value("Two Sum"));

		mockMvc.perform(get("/api/puzzles/10"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.difficulty").value("EASY"));

		mockMvc.perform(get("/api/puzzles/999"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PUZZLE_NOT_FOUND"));
	}

	@Test
	void createPuzzle_returns201WhenValidAnd400WhenInvalid() throws Exception {
		// Payload hợp lệ trả 201 Created; body rỗng vi phạm @Valid phải trả 400 INVALID_REQUEST.
		PuzzleDTO created = new PuzzleDTO(11, "Knapsack", "DP", PuzzleDifficulty.MEDIUM, 1, "algo", null, 2, "u2",
				Instant.EPOCH, List.of(), List.of("dp"));
		when(puzzleService.createPuzzle(any(), eq(TestData.firebaseUser()))).thenReturn(created);

		mockMvc.perform(post("/api/puzzles")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser())
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{
								  "communityId": 1,
								  "title": "Knapsack",
								  "content": "DP problem",
								  "difficulty": "MEDIUM",
								  "languages": [{"languageId": 1, "functionHeader": "int solve(int n)"}],
								  "tags": ["dp"],
								  "testcases": [{"input": "1", "output": "1"}]
								}
								"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(11));

		mockMvc.perform(post("/api/puzzles")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
	}
}
