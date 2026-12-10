package com.devclimb.user;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.exception.GlobalExceptionHandler;
import com.devclimb.common.security.FirebaseAuthenticationFilter;
import com.devclimb.post.PostService;
import com.devclimb.support.TestData;

// Kiểm thử HTTP cho UserController — Profile, Search & Follow (LI-I-03).
@ExtendWith(MockitoExtension.class)
@Tag("controller")
class UserControllerTest {

	@Mock
	private UserProfileService userProfileService;
	@Mock
	private PostService postService;
	@Mock
	private UserSearchService userSearchService;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new UserController(userProfileService, postService, userSearchService))
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	@Test
	void search_and_getProfile_returnOkOr404() throws Exception {
		// Tìm kiếm user trả về danh sách rút gọn (không lộ email); profile không tồn tại trả 404.
		when(userSearchService.search("an", 8)).thenReturn(List.of(new UserSearchResultDTO(8, "an", null)));
		when(userProfileService.getProfile(8, null)).thenReturn(
				new UserProfileDTO(8, "an", null, null, "bio", Instant.EPOCH, 2, 5, false));
		when(userProfileService.getProfile(99, null)).thenThrow(new ApiException(ErrorCode.PROFILE_NOT_FOUND));

		mockMvc.perform(get("/api/users").param("q", "an"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(8));

		mockMvc.perform(get("/api/users/8"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("an"));

		mockMvc.perform(get("/api/users/99"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"));
	}

	@Test
	void follow_and_unfollow_returnUpdatedStatus() throws Exception {
		// Theo dõi và hủy theo dõi trả về trạng thái và số follower mới nhất.
		when(userProfileService.followUser(eq(8), eq(TestData.firebaseUser())))
				.thenReturn(new FollowStatusDTO(true, 1, 6));
		when(userProfileService.unfollowUser(eq(8), eq(TestData.firebaseUser())))
				.thenReturn(new FollowStatusDTO(false, 1, 5));

		mockMvc.perform(post("/api/users/8/follow")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.following").value(true))
				.andExpect(jsonPath("$.followersCount").value(6));

		mockMvc.perform(delete("/api/users/8/follow")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.following").value(false))
				.andExpect(jsonPath("$.followersCount").value(5));
	}
}
