package com.devclimb.user;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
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
	@Mock
	private UserSettingsService userSettingsService;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders
				.standaloneSetup(new UserController(
						userProfileService, postService, userSearchService, userSettingsService))
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	@Test
	void search_and_getProfile_returnOkOr404() throws Exception {
		// Tìm kiếm user trả về danh sách rút gọn (không lộ email); profile không tồn tại trả 404.
		when(userSearchService.search("an", 8)).thenReturn(List.of(new UserSearchResultDTO(8, "an", null)));
		when(userProfileService.getProfile(8, null)).thenReturn(
				new UserProfileDTO(8, "an", null, null, "bio", Instant.EPOCH, 2, 5, false, true));
		when(userProfileService.getProfile(99, null)).thenThrow(new ApiException(ErrorCode.PROFILE_NOT_FOUND));

		mockMvc.perform(get("/api/users").param("q", "an"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(8));

		mockMvc.perform(get("/api/users/8"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("an"))
				.andExpect(jsonPath("$.admin").value(true));

		mockMvc.perform(get("/api/users/99"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"));
	}

	@Test
	void getFollowedUsers_returnsListForSignedInUser() throws Exception {
		// "me/following" phải khớp trước "/{id}", nếu không "me" bị hiểu là id và trả 400.
		when(userProfileService.getFollowedUsers(eq(TestData.firebaseUser())))
				.thenReturn(List.of(new UserSearchResultDTO(8, "an", "https://img/an.png")));

		mockMvc.perform(get("/api/users/me/following")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(8))
				.andExpect(jsonPath("$[0].name").value("an"));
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

	@Test
	void getMyWarnings_returnsWarnList() throws Exception {
		// Trả danh sách cảnh cáo của chính người dùng đang đăng nhập.
		when(userSettingsService.getMyWarnings(TestData.firebaseUser())).thenReturn(List.of(
				new UserWarnDTO(1, "Spam", "c/algorithms", "mod_linh", "Community", Instant.EPOCH,
						Instant.EPOCH.plusSeconds(3600), true)));

		mockMvc.perform(get("/api/users/me/warnings")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].source").value("c/algorithms"))
				.andExpect(jsonPath("$[0].active").value(true));
	}

	@Test
	void updateMyEmail_returnsUpdatedUserOrConflict() throws Exception {
		// Đổi email thành công trả 200; trùng email trả 409; sai định dạng trả 400.
		when(userSettingsService.updateMyEmail(eq(TestData.firebaseUser()), eq(new UpdateEmailRequest("new@example.com"))))
				.thenReturn(new UserDTO(7, "new@example.com", "user7", null, false));
		when(userSettingsService.updateMyEmail(eq(TestData.firebaseUser()), eq(new UpdateEmailRequest("dup@example.com"))))
				.thenThrow(new ApiException(ErrorCode.EMAIL_IN_USE));

		mockMvc.perform(patch("/api/users/me/email")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"new@example.com\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.email").value("new@example.com"));

		mockMvc.perform(patch("/api/users/me/email")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"dup@example.com\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("EMAIL_IN_USE"));

		mockMvc.perform(patch("/api/users/me/email")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser())
						.contentType(MediaType.APPLICATION_JSON)
						.content("{\"email\":\"not-an-email\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void deactivateMe_returnsNoContentOrConflictForOwner() throws Exception {
		// Tự vô hiệu hoá trả 204; nếu còn làm chủ cộng đồng trả 409.
		doNothing().when(userSettingsService).deactivateMyAccount(TestData.firebaseUser());

		mockMvc.perform(post("/api/users/me/deactivate")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser()))
				.andExpect(status().isNoContent());

		doThrow(new ApiException(ErrorCode.CANNOT_DEACTIVATE_COMMUNITY_OWNER))
				.when(userSettingsService).deactivateMyAccount(TestData.firebaseUser());

		mockMvc.perform(post("/api/users/me/deactivate")
						.requestAttr(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE, TestData.firebaseUser()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("CANNOT_DEACTIVATE_COMMUNITY_OWNER"));
	}
}
