package com.devclimb.auth;

import static com.devclimb.support.TestData.user;
import static com.devclimb.support.WebMvcSupport.BEARER_EXPIRED;
import static com.devclimb.support.WebMvcSupport.BEARER_VALID;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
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

// KH-I-02. FirebaseAuth là bản giả: token hợp lệ được xác minh, token hết hạn / sai bị ném FirebaseAuthException,
// còn thiếu header thì filter từ chối trước khi vào controller.
@WebMvcTest(controllers = AuthenticationController.class)
@Import(WebMvcSupport.FirebaseFilterConfiguration.class)
@Tag("controller")
class AuthenticationControllerTest {

	private static final String VALID_TOKEN_WITHOUT_PREFIX = WebMvcSupport.VALID_TOKEN;

	@Autowired
	private WebApplicationContext webApplicationContext;
	@Autowired
	private FirebaseAuth firebaseAuth;
	@MockitoBean
	private AuthenticationService authenticationService;
	private MockMvc mockMvc;

	@BeforeEach
	void givenValidAndExpiredTokens() {
		WebMvcSupport.acceptValidTokenAndRejectExpiredOne(firebaseAuth);
		mockMvc = WebMvcSupport.mockMvcWithFirebaseFilter(webApplicationContext, firebaseAuth);
		reset(authenticationService);
	}

	@Test
	void validTokenSignsInAndReturnsTheSyncedUser() throws Exception {
		when(authenticationService.signIn(any())).thenReturn(user(5));

		mockMvc.perform(post("/api/auth/session").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(5))
				.andExpect(jsonPath("$.email").value("user5@example.com"))
				.andExpect(jsonPath("$.name").value("user5"))
				.andExpect(jsonPath("$.admin").value(false));
	}

	@Test
	void signInHandsTheVerifiedFirebaseIdentityToTheService() throws Exception {
		when(authenticationService.signIn(any())).thenReturn(user(5));

		mockMvc.perform(post("/api/auth/session").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk());

		ArgumentCaptor<AuthenticatedFirebaseUser> identity = forClass(AuthenticatedFirebaseUser.class);
		verify(authenticationService).signIn(identity.capture());
		org.assertj.core.api.Assertions.assertThat(identity.getValue().firebaseUid()).isEqualTo("firebase-uid");
		org.assertj.core.api.Assertions.assertThat(identity.getValue().email()).isEqualTo("user@example.com");
	}

	@Test
	void currentUserReturnsTheSignedInProfile() throws Exception {
		when(authenticationService.findCurrentUser(any())).thenReturn(user(5));

		mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(5));
	}

	@Test
	void missingAuthorizationHeaderIsUnauthorized() throws Exception {
		mockMvc.perform(post("/api/auth/session")).andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("MISSING_TOKEN"));
		mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());

		verifyNoInteractions(authenticationService);
	}

	@Test
	void headerWithoutBearerPrefixIsUnauthorized() throws Exception {
		mockMvc.perform(post("/api/auth/session").header(HttpHeaders.AUTHORIZATION, VALID_TOKEN_WITHOUT_PREFIX))
				.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("MISSING_TOKEN"));

		verifyNoInteractions(authenticationService);
	}

	@Test
	void expiredOrInvalidTokenIsUnauthorized() throws Exception {
		mockMvc.perform(post("/api/auth/session").header(HttpHeaders.AUTHORIZATION, BEARER_EXPIRED))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

		verifyNoInteractions(authenticationService);
	}

	@Test
	void malformedTokenRejectedByFirebaseAsIllegalArgumentIsUnauthorized() throws Exception {
		when(firebaseAuth.verifyIdToken(anyString(), anyBoolean())).thenThrow(new IllegalArgumentException("empty"));

		mockMvc.perform(post("/api/auth/session").header(HttpHeaders.AUTHORIZATION, "Bearer "))
				.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
	}

	@Test
	void tokenIsCheckedForRevocation() throws Exception {
		when(authenticationService.signIn(any())).thenReturn(user(5));

		mockMvc.perform(post("/api/auth/session").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk());

		verify(firebaseAuth).verifyIdToken(WebMvcSupport.VALID_TOKEN, true);
		verify(firebaseAuth, never()).verifyIdToken(WebMvcSupport.VALID_TOKEN, false);
	}

	@Test
	void unverifiedEmailIsForbidden() throws Exception {
		when(authenticationService.signIn(any())).thenThrow(new ApiException(ErrorCode.EMAIL_NOT_VERIFIED));

		mockMvc.perform(post("/api/auth/session").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
	}

	@Test
	void disabledAccountIsForbidden() throws Exception {
		when(authenticationService.signIn(any())).thenThrow(new ApiException(ErrorCode.ACCOUNT_DISABLED));

		mockMvc.perform(post("/api/auth/session").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCOUNT_DISABLED"));
	}

	@Test
	void signedInTokenWithNoLocalAccountIsNotFound() throws Exception {
		when(authenticationService.findCurrentUser(any())).thenThrow(new ApiException(ErrorCode.USER_NOT_FOUND));

		mockMvc.perform(get("/api/auth/me").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
	}

	@Test
	void conflictingAccountIsReportedAsConflict() throws Exception {
		when(authenticationService.signIn(any())).thenThrow(new ApiException(ErrorCode.ACCOUNT_CONFLICT));

		mockMvc.perform(post("/api/auth/session").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isConflict());
	}
}
