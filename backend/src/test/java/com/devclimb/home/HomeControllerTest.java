package com.devclimb.home;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.devclimb.home.HomeSidebarResponse.TagCountDTO;
import com.devclimb.support.TestData;

// Kiểm thử tích hợp HTTP cho HomeController (LI-I-01).
@ExtendWith(MockitoExtension.class)
@Tag("controller")
class HomeControllerTest {

	@Mock
	private HomeService homeService;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new HomeController(homeService))
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	@Test
	void getFeed_returnsFeedResponseAndDefaultsNullBody() throws Exception {
		// Kiểm tra cả trường hợp gửi JSON đầy đủ và trường hợp bỏ trống body (mặc định debug=false).
		HomeFeedResponse response = new HomeFeedResponse("seed-123", List.of(), List.of(), List.of(), List.of(), true, null);
		when(homeService.getFeed(any(), any())).thenReturn(response);

		mockMvc.perform(post("/api/home/feed")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"seed\":\"seed-123\",\"batchSize\":25,\"debug\":true}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.seed").value("seed-123"))
				.andExpect(jsonPath("$.exhausted").value(true));

		mockMvc.perform(post("/api/home/feed")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser()))
				.andExpect(status().isOk());

		verify(homeService).getFeed(TestData.firebaseUser(), new HomeFeedRequest(null, null, null, null, null, null, false));
	}

	@Test
	void getFeed_propagatesUserNotFoundAs404() throws Exception {
		// GlobalExceptionHandler phải ánh xạ ApiException(USER_NOT_FOUND) thành HTTP 404.
		when(homeService.getFeed(any(), any())).thenThrow(new ApiException(ErrorCode.USER_NOT_FOUND));

		mockMvc.perform(post("/api/home/feed")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{}"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
	}

	@Test
	void getSidebar_returnsContestsAndTrendingTags() throws Exception {
		HomeSidebarResponse sidebar = new HomeSidebarResponse(
				List.of(),
				List.of(new TagCountDTO("dp", 4L)),
				List.of(new TagCountDTO("java", 7L)));
		when(homeService.getSidebar()).thenReturn(sidebar);

		mockMvc.perform(get("/api/home/sidebar"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.trendingPuzzleTags[0].label").value("dp"))
				.andExpect(jsonPath("$.trendingPostTags[0].count").value(7));
	}
}
