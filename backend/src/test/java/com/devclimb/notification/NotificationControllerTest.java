package com.devclimb.notification;

import static com.devclimb.support.WebMvcSupport.BEARER_EXPIRED;
import static com.devclimb.support.WebMvcSupport.BEARER_VALID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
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

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.support.WebMvcSupport;
import com.google.firebase.auth.FirebaseAuth;

// KH-I-01. Đi qua FirebaseAuthenticationFilter thật nên 401 là kết quả của chính filter, 403/404 do GlobalExceptionHandler.
@WebMvcTest(controllers = { NotificationController.class, NotificationSubscriptionController.class })
@Import(WebMvcSupport.FirebaseFilterConfiguration.class)
@Tag("controller")
class NotificationControllerTest {

	@Autowired
	private WebApplicationContext webApplicationContext;
	@Autowired
	private FirebaseAuth firebaseAuth;
	private MockMvc mockMvc;
	@MockitoBean
	private NotificationService notificationService;
	@MockitoBean
	private NotificationSubscriptionService subscriptionService;

	@BeforeEach
	void givenValidAndExpiredTokens() {
		WebMvcSupport.acceptValidTokenAndRejectExpiredOne(firebaseAuth);
		mockMvc = WebMvcSupport.mockMvcWithFirebaseFilter(webApplicationContext, firebaseAuth);
		reset(notificationService, subscriptionService);
	}

	private static NotificationDTO notification(int id, boolean read) {
		return new NotificationDTO(id, "user2 mentioned you in a post", false, read,
				Instant.parse("2026-12-01T00:00:00Z"), 2, "user2", null, 5, 10, "algorithms", null, null);
	}

	@Test
	void listReturnsThePageAndTheNextCursor() throws Exception {
		when(notificationService.list(any(AuthenticatedFirebaseUser.class), isNull(), isNull(), eq(false), isNull()))
				.thenReturn(new NotificationPageDTO(List.of(notification(30, false), notification(29, true)), 29));

		mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.notifications.length()").value(2))
				.andExpect(jsonPath("$.notifications[0].id").value(30))
				.andExpect(jsonPath("$.notifications[0].kind").value("MENTION"))
				.andExpect(jsonPath("$.notifications[1].read").value(true))
				.andExpect(jsonPath("$.nextCursor").value(29));
	}

	@Test
	void listPassesCursorCategoryUnreadAndRangeToTheService() throws Exception {
		when(notificationService.list(any(), eq(50), eq("ACTIVITY"), eq(true), eq("WEEK")))
				.thenReturn(new NotificationPageDTO(List.of(), null));

		mockMvc.perform(get("/api/notifications").param("before", "50").param("category", "ACTIVITY")
				.param("unread", "true").param("range", "WEEK").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.notifications.length()").value(0));

		verify(notificationService).list(any(), eq(50), eq("ACTIVITY"), eq(true), eq("WEEK"));
	}

	@Test
	void unknownCategoryIsRejectedAsABadRequest() throws Exception {
		when(notificationService.list(any(), any(), eq("NOPE"), eq(false), any()))
				.thenThrow(new ApiException(ErrorCode.INVALID_REQUEST));

		mockMvc.perform(get("/api/notifications").param("category", "NOPE").header(HttpHeaders.AUTHORIZATION,
				BEARER_VALID)).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
	}

	@Test
	void unreadCountReturnsTheNumberOfUnreadNotifications() throws Exception {
		when(notificationService.countUnread(any())).thenReturn(7L);

		mockMvc.perform(get("/api/notifications/unread-count").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.count").value(7));
	}

	@Test
	void markReadReturnsNoContent() throws Exception {
		mockMvc.perform(post("/api/notifications/30/read").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isNoContent());

		verify(notificationService).markRead(any(), eq(30));
	}

	@Test
	void markingSomeoneElsesNotificationReadIsNotFound() throws Exception {
		doThrow(new ApiException(ErrorCode.NOTIFICATION_NOT_FOUND)).when(notificationService).markRead(any(), eq(99));

		mockMvc.perform(post("/api/notifications/99/read").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_FOUND"));
	}

	@Test
	void markAllReadReturnsNoContent() throws Exception {
		mockMvc.perform(post("/api/notifications/read-all").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isNoContent());

		verify(notificationService).markAllRead(any());
	}

	@Test
	void nonNumericNotificationIdIsABadRequest() throws Exception {
		mockMvc.perform(post("/api/notifications/abc/read").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isBadRequest());
	}

	@Test
	void everyNotificationEndpointRejectsAMissingToken() throws Exception {
		mockMvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("MISSING_TOKEN"));
		mockMvc.perform(get("/api/notifications/unread-count")).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/notifications/1/read")).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/notifications/read-all")).andExpect(status().isUnauthorized());

		verifyNoInteractions(notificationService);
	}

	@Test
	void expiredTokenIsRejectedWith401() throws Exception {
		mockMvc.perform(get("/api/notifications").header(HttpHeaders.AUTHORIZATION, BEARER_EXPIRED))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

		verifyNoInteractions(notificationService);
	}

	@Test
	void subscribingToACommunityReturnsTheNewStatus() throws Exception {
		when(subscriptionService.subscribeToCommunity(any(), eq("algorithms")))
				.thenReturn(new SubscriptionStatusDTO(true));

		mockMvc.perform(put("/api/communities/algorithms/subscription").header(HttpHeaders.AUTHORIZATION,
				BEARER_VALID)).andExpect(status().isOk()).andExpect(jsonPath("$.subscribed").value(true));
	}

	@Test
	void unsubscribingFromACommunityReturnsTheNewStatus() throws Exception {
		when(subscriptionService.unsubscribeFromCommunity(any(), eq("algorithms")))
				.thenReturn(new SubscriptionStatusDTO(false));

		mockMvc.perform(delete("/api/communities/algorithms/subscription").header(HttpHeaders.AUTHORIZATION,
				BEARER_VALID)).andExpect(status().isOk()).andExpect(jsonPath("$.subscribed").value(false));
	}

	@Test
	void subscriptionStatusCanBeRead() throws Exception {
		when(subscriptionService.communityStatus(any(), eq("algorithms"))).thenReturn(new SubscriptionStatusDTO(true));

		mockMvc.perform(get("/api/communities/algorithms/subscription").header(HttpHeaders.AUTHORIZATION,
				BEARER_VALID)).andExpect(status().isOk()).andExpect(jsonPath("$.subscribed").value(true));
	}

	@Test
	void subscribingToAPrivateCommunityYouCannotSeeIsNotFound() throws Exception {
		when(subscriptionService.subscribeToCommunity(any(), eq("secret")))
				.thenThrow(new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));

		mockMvc.perform(put("/api/communities/secret/subscription").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("COMMUNITY_NOT_FOUND"));
	}

	@Test
	void ringingTheBellOfYourselfIsForbidden() throws Exception {
		when(subscriptionService.ringUserBell(any(), eq(1))).thenThrow(new ApiException(ErrorCode.PERMISSION_DENIED));

		mockMvc.perform(put("/api/users/1/bell").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
	}

	@Test
	void mutingAUserBellReturnsTheNewStatus() throws Exception {
		when(subscriptionService.muteUserBell(any(), eq(2))).thenReturn(new SubscriptionStatusDTO(false));

		mockMvc.perform(delete("/api/users/2/bell").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk()).andExpect(jsonPath("$.subscribed").value(false));
	}

	@Test
	void subscriptionEndpointsRejectAnonymousCalls() throws Exception {
		mockMvc.perform(put("/api/communities/algorithms/subscription")).andExpect(status().isUnauthorized());
		mockMvc.perform(delete("/api/communities/algorithms/subscription")).andExpect(status().isUnauthorized());
		mockMvc.perform(put("/api/users/2/bell")).andExpect(status().isUnauthorized());
		mockMvc.perform(delete("/api/users/2/bell")).andExpect(status().isUnauthorized());

		verifyNoInteractions(subscriptionService);
	}
}
