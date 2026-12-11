package com.devclimb.admin;

import static com.devclimb.support.WebMvcSupport.BEARER_EXPIRED;
import static com.devclimb.support.WebMvcSupport.BEARER_VALID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import com.devclimb.common.exception.ApiException;
import com.devclimb.community.DeleteCommunityRequest;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.support.WebMvcSupport;
import com.google.firebase.auth.FirebaseAuth;

// KH-I-05. Kiểm duyệt toàn hệ thống: quản trị viên cảnh cáo / ban / bỏ ban người dùng và cộng đồng,
// người dùng thường bị từ chối (403), người dùng đã bị khoá bị chặn khi gọi API được bảo vệ.
@WebMvcTest(controllers = AdminController.class)
@Import(WebMvcSupport.FirebaseFilterConfiguration.class)
@Tag("controller")
class AdminControllerTest {

	private static final String WARN_BODY = "{\"type\":\"SPAM\",\"content\":\"Quảng cáo liên tục\",\"durationDays\":30}";
	private static final String BAN_BODY = "{\"type\":\"HARASSMENT_OR_BULLYING\",\"reason\":\"Quấy rối thành viên\"}";

	@Autowired
	private WebApplicationContext webApplicationContext;
	@Autowired
	private FirebaseAuth firebaseAuth;
	@MockitoBean
	private AdminModerationService moderationService;
	@MockitoBean
	private AdminStatsService statsService;
	private MockMvc mockMvc;

	@BeforeEach
	void givenSignedInUser() {
		WebMvcSupport.acceptValidTokenAndRejectExpiredOne(firebaseAuth);
		mockMvc = WebMvcSupport.mockMvcWithFirebaseFilter(webApplicationContext, firebaseAuth);
	}

	@Test
	void anAdminBansAUserAndTheServiceReceivesTheReasonAndType() throws Exception {
		mockMvc.perform(post("/api/admin/users/7/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(BAN_BODY)).andExpect(status().isNoContent());

		ArgumentCaptor<AdminBanRequest> request = ArgumentCaptor.forClass(AdminBanRequest.class);
		verify(moderationService).banUser(any(), eq(7), request.capture());
		assertThat(request.getValue())
				.isEqualTo(new AdminBanRequest(ViolationType.HARASSMENT_OR_BULLYING, "Quấy rối thành viên"));
	}

	@Test
	void anAdminUnbansAUser() throws Exception {
		mockMvc.perform(delete("/api/admin/users/7/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isNoContent());

		verify(moderationService).unbanUser(any(), eq(7));
	}

	@Test
	void warningAUserReturnsCreatedWithTheWarnCountAndWhetherTheyWereBanned() throws Exception {
		when(moderationService.warnUser(any(), eq(7), any())).thenReturn(new AdminWarnResultDTO(31, 4, 3, true));

		mockMvc.perform(post("/api/admin/users/7/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(WARN_BODY)).andExpect(status().isCreated())
				.andExpect(jsonPath("$.warnId").value(31)).andExpect(jsonPath("$.activeWarns").value(4))
				.andExpect(jsonPath("$.maxWarns").value(3)).andExpect(jsonPath("$.banned").value(true));
	}

	@Test
	void whenTheServiceRejectsANonAdminEveryUserModerationEndpointAnswersForbidden() throws Exception {
		ApiException notAdmin = new ApiException(ErrorCode.ADMIN_REQUIRED);
		when(moderationService.warnUser(any(), any(), any())).thenThrow(notAdmin);
		doThrow(notAdmin).when(moderationService).banUser(any(), any(), any());
		doThrow(notAdmin).when(moderationService).unbanUser(any(), any());
		when(moderationService.listUsers(any(), any(), any(), eq(0), eq(20))).thenThrow(notAdmin);

		mockMvc.perform(post("/api/admin/users/7/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(WARN_BODY)).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
		mockMvc.perform(post("/api/admin/users/7/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(BAN_BODY)).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
		mockMvc.perform(delete("/api/admin/users/7/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
	}

	@Test
	void whenTheServiceRejectsADisabledAccountTheEndpointAnswersForbidden() throws Exception {
		when(moderationService.listUsers(any(), any(), any(), eq(0), eq(20)))
				.thenThrow(new ApiException(ErrorCode.ACCOUNT_DISABLED));

		mockMvc.perform(get("/api/admin/users").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));
	}

	@Test
	void anAdminCannotModerateThemselvesOrAnotherAdmin() throws Exception {
		doThrow(new ApiException(ErrorCode.CANNOT_MODERATE_SELF)).when(moderationService).banUser(any(), eq(1), any());
		doThrow(new ApiException(ErrorCode.CANNOT_MODERATE_ADMIN)).when(moderationService).banUser(any(), eq(2), any());

		mockMvc.perform(post("/api/admin/users/1/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(BAN_BODY)).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CANNOT_MODERATE_SELF"));
		mockMvc.perform(post("/api/admin/users/2/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(BAN_BODY)).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("CANNOT_MODERATE_ADMIN"));
	}

	@Test
	void banningAnAlreadyBannedUserAndUnbanningAnActiveUserAreConflicts() throws Exception {
		doThrow(new ApiException(ErrorCode.TARGET_ALREADY_BANNED)).when(moderationService).banUser(any(), eq(7), any());
		doThrow(new ApiException(ErrorCode.TARGET_NOT_BANNED)).when(moderationService).unbanUser(any(), eq(8));

		mockMvc.perform(post("/api/admin/users/7/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(BAN_BODY)).andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("TARGET_ALREADY_BANNED"));
		mockMvc.perform(delete("/api/admin/users/8/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("TARGET_NOT_BANNED"));
	}

	@Test
	void moderatingAUserThatDoesNotExistIsNotFound() throws Exception {
		doThrow(new ApiException(ErrorCode.PROFILE_NOT_FOUND)).when(moderationService).banUser(any(), eq(404), any());

		mockMvc.perform(post("/api/admin/users/404/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(BAN_BODY)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"));
	}

	@Test
	void anEmptyWarningRejectedByTheServiceAnswersBadRequest() throws Exception {
		when(moderationService.warnUser(any(), eq(7), any()))
				.thenThrow(new ApiException(ErrorCode.WARN_CONTENT_EMPTY));

		mockMvc.perform(post("/api/admin/users/7/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"   \"}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("WARN_CONTENT_EMPTY"));
	}

	@Test
	void anUnreadableOrNonNumericRequestIsABadRequestAndNeverReachesTheService() throws Exception {
		mockMvc.perform(post("/api/admin/users/7/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("not json")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
		mockMvc.perform(post("/api/admin/users/abc/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(BAN_BODY)).andExpect(status().isBadRequest());

		verifyNoInteractions(moderationService);
	}

	@Test
	void listingUsersPassesTheFiltersAndReturnsThePage() throws Exception {
		AdminUserDTO user = new AdminUserDTO(7, "idk", "idk@example.com", null, false, true, Instant.parse("2026-12-01T00:00:00Z"),
				2);
		when(moderationService.listUsers(any(), eq("id"), eq("banned"), eq(1), eq(5)))
				.thenReturn(new AdminPageDTO<>(List.of(user), 1, 5, 6));

		mockMvc.perform(get("/api/admin/users").param("query", "id").param("status", "banned").param("page", "1")
				.param("size", "5").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)).andExpect(status().isOk())
				.andExpect(jsonPath("$.items[0].name").value("idk")).andExpect(jsonPath("$.items[0].activeWarns").value(2))
				.andExpect(jsonPath("$.total").value(6)).andExpect(jsonPath("$.page").value(1));
	}

	@Test
	void anInvalidStatusFilterIsABadRequest() throws Exception {
		when(moderationService.listUsers(any(), any(), eq("weird"), eq(0), eq(20)))
				.thenThrow(new ApiException(ErrorCode.INVALID_REQUEST));

		mockMvc.perform(get("/api/admin/users").param("status", "weird").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isBadRequest());
	}

	@Test
	void listingUserWarningsReturnsTheHistory() throws Exception {
		AdminWarnDTO warn = new AdminWarnDTO(3, ViolationType.SPAM, "Spam", true, Instant.parse("2026-12-01T00:00:00Z"),
				Instant.parse("2027-03-01T00:00:00Z"), "admin");
		when(moderationService.listUserWarnings(any(), eq(7))).thenReturn(List.of(warn));

		mockMvc.perform(get("/api/admin/users/7/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0].type").value("SPAM"))
				.andExpect(jsonPath("$[0].active").value(true)).andExpect(jsonPath("$[0].warnerName").value("admin"));
	}

	@Test
	void anAdminWarnsBansAndUnbansACommunity() throws Exception {
		when(moderationService.warnCommunity(any(), eq(10), any())).thenReturn(new AdminWarnResultDTO(5, 1, 3, false));

		mockMvc.perform(post("/api/admin/communities/10/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(WARN_BODY)).andExpect(status().isCreated())
				.andExpect(jsonPath("$.banned").value(false));
		mockMvc.perform(post("/api/admin/communities/10/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(BAN_BODY)).andExpect(status().isNoContent());
		mockMvc.perform(delete("/api/admin/communities/10/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isNoContent());

		verify(moderationService).banCommunity(any(), eq(10), any());
		verify(moderationService).unbanCommunity(any(), eq(10));
	}

	@Test
	void anOrdinaryUserIsForbiddenFromCommunityModeration() throws Exception {
		doThrow(new ApiException(ErrorCode.ADMIN_REQUIRED)).when(moderationService).banCommunity(any(), any(), any());

		mockMvc.perform(post("/api/admin/communities/10/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(BAN_BODY)).andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("ADMIN_REQUIRED"));
	}

	@Test
	void moderatingACommunityThatDoesNotExistIsNotFound() throws Exception {
		doThrow(new ApiException(ErrorCode.COMMUNITY_NOT_FOUND)).when(moderationService).banCommunity(any(), eq(404),
				any());

		mockMvc.perform(post("/api/admin/communities/404/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(BAN_BODY)).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("COMMUNITY_NOT_FOUND"));
	}

	@Test
	void aConfirmationMismatchRejectedByTheServiceAnswersBadRequest() throws Exception {
		doThrow(new ApiException(ErrorCode.DELETE_CONFIRMATION_MISMATCH)).when(moderationService)
				.deleteCommunity(any(), eq(10), any());

		mockMvc.perform(delete("/api/admin/communities/10").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"confirmName\":\"wrong\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("DELETE_CONFIRMATION_MISMATCH"));
	}

	@Test
	void deletingACommunityWithTheRightNameReturnsNoContent() throws Exception {
		mockMvc.perform(delete("/api/admin/communities/10").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"confirmName\":\"algorithms\"}"))
				.andExpect(status().isNoContent());

		ArgumentCaptor<DeleteCommunityRequest> captor = ArgumentCaptor.forClass(DeleteCommunityRequest.class);
		verify(moderationService).deleteCommunity(any(), eq(10), captor.capture());
		assertThat(captor.getValue().confirmName()).isEqualTo("algorithms");
	}

	@Test
	void requestsWithoutAValidTokenAreRejectedBeforeReachingTheService() throws Exception {
		mockMvc.perform(post("/api/admin/users/7/ban").contentType(MediaType.APPLICATION_JSON).content(BAN_BODY))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/admin/users/7/ban").header(HttpHeaders.AUTHORIZATION, BEARER_EXPIRED)
				.contentType(MediaType.APPLICATION_JSON).content(BAN_BODY)).andExpect(status().isUnauthorized());

		verifyNoInteractions(moderationService);
	}
}
