package com.devclimb.home;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.exception.GlobalExceptionHandler;
import com.devclimb.common.security.FirebaseAuthenticationFilter;
import com.devclimb.support.TestData;

@ExtendWith(MockitoExtension.class)
@Tag("controller")
class PostSearchControllerTest {

	@Mock
	private PostSearchService postSearchService;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new PostSearchController(postSearchService))
				.setControllerAdvice(new GlobalExceptionHandler()).build();
	}

	@Test
	void search_passesTextRepeatedTagsAndCursorToTheService() throws Exception {
		when(postSearchService.search(any(), any(), any(), any(), any()))
				.thenReturn(new PostSearchResponse(List.of(), 55));

		mockMvc.perform(get("/api/posts/search").param("q", "binary search").param("tag", "java").param("tag", "dp")
				.param("before", "90").param("limit", "10")
				.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser()))
				.andExpect(status().isOk()).andExpect(jsonPath("$.nextCursor").value(55))
				.andExpect(jsonPath("$.posts").isEmpty());

		verify(postSearchService).search(TestData.firebaseUser(), "binary search", List.of("java", "dp"), 90, 10);
	}

	@Test
	void search_passesOrGroupsUnchangedToTheService() throws Exception {
		when(postSearchService.search(any(), any(), any(), any(), any()))
				.thenReturn(new PostSearchResponse(List.of(), null));

		mockMvc.perform(get("/api/posts/search").param("tag", "java||python").param("tag", "array")
				.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser()))
				.andExpect(status().isOk());

		verify(postSearchService).search(TestData.firebaseUser(), null, List.of("java||python", "array"), null, null);
	}

	@Test
	void search_withoutParametersStillCallsTheService() throws Exception {
		when(postSearchService.search(any(), any(), any(), any(), any()))
				.thenReturn(new PostSearchResponse(List.of(), null));

		mockMvc.perform(get("/api/posts/search")
				.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser()))
				.andExpect(status().isOk());

		verify(postSearchService).search(TestData.firebaseUser(), null, null, null, null);
	}

	@Test
	void search_propagatesServiceErrors() throws Exception {
		when(postSearchService.search(any(), any(), any(), any(), any()))
				.thenThrow(new ApiException(ErrorCode.USER_NOT_FOUND));

		mockMvc.perform(get("/api/posts/search").param("q", "x")
				.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser()))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
	}
}
