package com.devclimb.moderation;

import static com.devclimb.support.WebMvcSupport.BEARER_EXPIRED;
import static com.devclimb.support.WebMvcSupport.BEARER_VALID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.BannedMemberDTO;
import com.devclimb.support.WebMvcSupport;
import com.google.firebase.auth.FirebaseAuth;

// KH-I-03, phần kiểm duyệt trong cộng đồng: cảnh cáo, ban / bỏ ban, đổi maxWarns.
// Các trường hợp: hợp lệ (200/201/204), sai dữ liệu (400), thiếu quyền (403), không tồn tại (404), chưa đăng nhập (401).
@WebMvcTest(controllers = ModerationController.class)
@Import(WebMvcSupport.FirebaseFilterConfiguration.class)
@Tag("controller")
class ModerationControllerTest {

	private static final String BASE = "/api/communities/algorithms";
	private static final Instant START = Instant.parse("2026-12-01T00:00:00Z");

	@Autowired
	private WebApplicationContext webApplicationContext;
	@Autowired
	private FirebaseAuth firebaseAuth;
	@MockitoBean
	private WarnService warnService;
	@MockitoBean
	private BanService banService;
	@MockitoBean
	private WarnLimitService warnLimitService;
	private MockMvc mockMvc;

	@BeforeEach
	void givenSignedInUser() {
		WebMvcSupport.acceptValidTokenAndRejectExpiredOne(firebaseAuth);
		mockMvc = WebMvcSupport.mockMvcWithFirebaseFilter(webApplicationContext, firebaseAuth);
		reset(warnService, banService, warnLimitService);
	}

	private static WarnDTO warnDto(int id, long activeWarns, int maxWarns, boolean banned) {
		return new WarnDTO(id, 7, 1, "owner", "Spam bài viết", START, START.plusSeconds(86400L * 30), null, null, null,
				activeWarns, maxWarns, banned);
	}

	@Test
	void warningAMemberReturnsCreatedWithTheCountersAndPassesTheRequest() throws Exception {
		when(warnService.warn(any(), eq("algorithms"), eq(7), any())).thenReturn(warnDto(5, 2, 3, false));

		mockMvc.perform(post(BASE + "/members/7/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\":\"Spam bài viết\",\"durationDays\":30,\"postId\":12}"))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(5))
				.andExpect(jsonPath("$.activeWarns").value(2)).andExpect(jsonPath("$.maxWarns").value(3))
				.andExpect(jsonPath("$.banned").value(false));

		ArgumentCaptor<WarnRequest> request = ArgumentCaptor.forClass(WarnRequest.class);
		verify(warnService).warn(any(), eq("algorithms"), eq(7), request.capture());
		assertThat(request.getValue()).isEqualTo(new WarnRequest("Spam bài viết", 30, 12));
	}

	@Test
	void theWarningThatCrossesTheLimitReportsThatTheMemberWasBanned() throws Exception {
		when(warnService.warn(any(), eq("algorithms"), eq(7), any())).thenReturn(warnDto(8, 4, 3, true));

		mockMvc.perform(post(BASE + "/members/7/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"Lần cuối\"}"))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.banned").value(true))
				.andExpect(jsonPath("$.activeWarns").value(4));
	}

	@Test
	void warningWithAnEmptyTooLongOrInvalidDurationIsABadRequest() throws Exception {
		when(warnService.warn(any(), any(), any(), eq(new WarnRequest("  ", null, null))))
				.thenThrow(new ApiException(ErrorCode.WARN_CONTENT_EMPTY));
		when(warnService.warn(any(), any(), any(), eq(new WarnRequest("x", 400, null))))
				.thenThrow(new ApiException(ErrorCode.WARN_DURATION_INVALID));
		when(warnService.warn(any(), any(), any(), eq(new WarnRequest("x", null, 99))))
				.thenThrow(new ApiException(ErrorCode.WARN_POST_INVALID));

		mockMvc.perform(post(BASE + "/members/7/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"  \"}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("WARN_CONTENT_EMPTY"));
		mockMvc.perform(post(BASE + "/members/7/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"x\",\"durationDays\":400}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("WARN_DURATION_INVALID"));
		mockMvc.perform(post(BASE + "/members/7/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"x\",\"postId\":99}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("WARN_POST_INVALID"));
	}

	@Test
	void warningWithoutThePermissionOrTheOwnerIsForbidden() throws Exception {
		when(warnService.warn(any(), eq("algorithms"), eq(7), any()))
				.thenThrow(new ApiException(ErrorCode.PERMISSION_DENIED));
		when(warnService.warn(any(), eq("algorithms"), eq(1), any()))
				.thenThrow(new ApiException(ErrorCode.MEMBER_PROTECTED));

		mockMvc.perform(post(BASE + "/members/7/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"x\"}"))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
		mockMvc.perform(post(BASE + "/members/1/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"x\"}"))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("MEMBER_PROTECTED"));
	}

	@Test
	void warningInAnUnknownCommunityOrAnUnknownMemberIsNotFound() throws Exception {
		when(warnService.warn(any(), eq("ghost"), any(), any()))
				.thenThrow(new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
		when(warnService.warn(any(), eq("algorithms"), eq(404), any()))
				.thenThrow(new ApiException(ErrorCode.PROFILE_NOT_FOUND));

		mockMvc.perform(post("/api/communities/ghost/members/7/warnings")
				.header(HttpHeaders.AUTHORIZATION, BEARER_VALID).contentType(MediaType.APPLICATION_JSON)
				.content("{\"content\":\"x\"}")).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("COMMUNITY_NOT_FOUND"));
		mockMvc.perform(post(BASE + "/members/404/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"content\":\"x\"}"))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PROFILE_NOT_FOUND"));
	}

	@Test
	void listingWarningsOfAMemberAndMyOwnWarningsReturnsThem() throws Exception {
		when(warnService.listActiveWarns(any(), eq("algorithms"), eq(7))).thenReturn(List.of(warnDto(5, 1, 3, false)));
		when(warnService.listMyActiveWarns(any(), eq("algorithms"))).thenReturn(List.of(warnDto(6, 1, 3, false)));

		mockMvc.perform(get(BASE + "/members/7/warnings").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(5))
				.andExpect(jsonPath("$[0].warnerName").value("owner"));
		mockMvc.perform(get(BASE + "/warnings/mine").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(6));
	}

	@Test
	void banningAndUnbanningAMemberReturnNoContent() throws Exception {
		mockMvc.perform(post(BASE + "/members/7/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isNoContent());
		mockMvc.perform(delete(BASE + "/members/7/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isNoContent());

		verify(banService).ban(any(), eq("algorithms"), eq(7));
		verify(banService).unban(any(), eq("algorithms"), eq(7));
	}

	@Test
	void banningWithoutThePermissionIsForbiddenAndAnUnknownMemberIsNotFound() throws Exception {
		doThrow(new ApiException(ErrorCode.PERMISSION_DENIED)).when(banService).ban(any(), any(), eq(7));
		doThrow(new ApiException(ErrorCode.PROFILE_NOT_FOUND)).when(banService).unban(any(), any(), eq(404));

		mockMvc.perform(post(BASE + "/members/7/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
		mockMvc.perform(delete(BASE + "/members/404/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isNotFound());
	}

	@Test
	void listingBannedMembersReturnsThem() throws Exception {
		when(banService.listBanned(any(), eq("algorithms"))).thenReturn(List.of(new BannedMemberDTO(7, "idk", null)));

		mockMvc.perform(get(BASE + "/bans").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0].userId").value(7))
				.andExpect(jsonPath("$[0].name").value("idk"));
	}

	@Test
	void changingMaxWarnsReturnsTheNewLimitAndTheMembersBannedByIt() throws Exception {
		when(warnLimitService.changeLimit(any(), eq("algorithms"), any()))
				.thenReturn(new MaxWarnsChangeDTO(2, List.of(new BannedMemberDTO(7, "idk", null))));

		mockMvc.perform(put(BASE + "/max-warns").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"maxWarns\":2,\"endedWarnIds\":[4,5]}"))
				.andExpect(status().isOk()).andExpect(jsonPath("$.maxWarns").value(2))
				.andExpect(jsonPath("$.bannedMembers[0].userId").value(7));

		ArgumentCaptor<ChangeMaxWarnsRequest> request = ArgumentCaptor.forClass(ChangeMaxWarnsRequest.class);
		verify(warnLimitService).changeLimit(any(), eq("algorithms"), request.capture());
		assertThat(request.getValue()).isEqualTo(new ChangeMaxWarnsRequest(2, List.of(4, 5)));
	}

	@Test
	void anOutOfRangeMaxWarnsIsABadRequestAndANonOwnerIsForbidden() throws Exception {
		when(warnLimitService.changeLimit(any(), any(), eq(new ChangeMaxWarnsRequest(0, null))))
				.thenThrow(new ApiException(ErrorCode.MAX_WARNS_INVALID));
		when(warnLimitService.changeLimit(any(), any(), eq(new ChangeMaxWarnsRequest(5, null))))
				.thenThrow(new ApiException(ErrorCode.COMMUNITY_FORBIDDEN));

		mockMvc.perform(put(BASE + "/max-warns").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"maxWarns\":0}"))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("MAX_WARNS_INVALID"));
		mockMvc.perform(put(BASE + "/max-warns").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"maxWarns\":5}"))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("COMMUNITY_FORBIDDEN"));
	}

	@Test
	void previewingWhoExceedsANewLimitReturnsTheirActiveWarnings() throws Exception {
		when(warnLimitService.listOverLimit(any(), eq("algorithms"), eq(2))).thenReturn(
				List.of(new OverLimitMemberDTO(7, "idk", null, List.of(new ActiveWarnDTO(4, "Spam", START, START.plusSeconds(60))))));

		mockMvc.perform(get(BASE + "/max-warns/over-limit").param("maxWarns", "2")
				.header(HttpHeaders.AUTHORIZATION, BEARER_VALID)).andExpect(status().isOk())
				.andExpect(jsonPath("$[0].name").value("idk")).andExpect(jsonPath("$[0].warnings[0].id").value(4));
	}

	@Test
	void aMissingOrNonNumericParameterOrBodyIsABadRequestAndNeverReachesTheServices() throws Exception {
		mockMvc.perform(get(BASE + "/max-warns/over-limit").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isBadRequest());
		mockMvc.perform(get(BASE + "/max-warns/over-limit").param("maxWarns", "abc")
				.header(HttpHeaders.AUTHORIZATION, BEARER_VALID)).andExpect(status().isBadRequest());
		mockMvc.perform(put(BASE + "/max-warns").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("not json")).andExpect(status().isBadRequest());
		mockMvc.perform(post(BASE + "/members/abc/ban").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(warnService, banService, warnLimitService);
	}

	@Test
	void requestsWithoutAValidTokenAreRejectedBeforeReachingTheServices() throws Exception {
		mockMvc.perform(post(BASE + "/members/7/ban")).andExpect(status().isUnauthorized());
		mockMvc.perform(put(BASE + "/max-warns").header(HttpHeaders.AUTHORIZATION, BEARER_EXPIRED)
				.contentType(MediaType.APPLICATION_JSON).content("{\"maxWarns\":2}")).andExpect(status().isUnauthorized());

		verifyNoInteractions(warnService, banService, warnLimitService);
	}
}
