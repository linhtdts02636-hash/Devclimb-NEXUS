package com.devclimb.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.devclimb.common.exception.ErrorCode;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
class FirebaseAuthenticationFilterTest {

	@Mock
	private FirebaseAuth firebaseAuth;

	private FirebaseAuthenticationFilter filter;

	@BeforeEach
	void setUp() {
		filter = new FirebaseAuthenticationFilter(firebaseAuth);
	}

	private MockHttpServletRequest apiRequest(String method, String path) {
		MockHttpServletRequest request = new MockHttpServletRequest(method, path);
		request.setServletPath(path);
		return request;
	}

	@Test
	void shouldNotFilter_opensOnlyTheHealthEndpointsOfActuator() {
		assertThat(filter.shouldNotFilter(apiRequest("GET", "/actuator/health"))).isTrue();
		assertThat(filter.shouldNotFilter(apiRequest("GET", "/actuator/health/readiness"))).isTrue();
		assertThat(filter.shouldNotFilter(apiRequest("GET", "/actuator/env"))).isFalse();
	}

	@Test
	void shouldNotFilter_skipsOptionsRequestsAndChecksApiRequests() {
		MockHttpServletRequest options = apiRequest("OPTIONS", "/api/puzzles");
		MockHttpServletRequest get = apiRequest("GET", "/api/puzzles");

		assertThat(filter.shouldNotFilter(options)).isTrue();
		assertThat(filter.shouldNotFilter(get)).isFalse();
	}

	@Test
	void doFilterInternal_rejectsMissingOrNonBearerAuthorizationHeader() throws Exception {
		MockHttpServletRequest missingHeader = apiRequest("GET", "/api/auth/me");
		MockHttpServletResponse response1 = new MockHttpServletResponse();
		MockFilterChain chain1 = new MockFilterChain();

		filter.doFilter(missingHeader, response1, chain1);

		assertThat(response1.getStatus()).isEqualTo(401);
		assertThat(response1.getContentAsString()).contains(ErrorCode.MISSING_TOKEN.name());
		assertThat(chain1.getRequest()).isNull();

		MockHttpServletRequest basicHeader = apiRequest("GET", "/api/auth/me");
		basicHeader.addHeader(HttpHeaders.AUTHORIZATION, "Basic abc123");
		MockHttpServletResponse response2 = new MockHttpServletResponse();
		MockFilterChain chain2 = new MockFilterChain();

		filter.doFilter(basicHeader, response2, chain2);

		assertThat(response2.getStatus()).isEqualTo(401);
		assertThat(response2.getContentAsString()).contains(ErrorCode.MISSING_TOKEN.name());
		verifyNoInteractions(firebaseAuth);
	}

	@Test
	void doFilterInternal_rejectsInvalidOrRevokedFirebaseToken() throws Exception {
		FirebaseAuthException authException = mock(FirebaseAuthException.class);
		when(firebaseAuth.verifyIdToken("bad-token", true)).thenThrow(authException);

		MockHttpServletRequest request = apiRequest("GET", "/api/auth/me");
		request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer bad-token");
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();

		filter.doFilter(request, response, chain);

		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(response.getContentAsString()).contains(ErrorCode.INVALID_TOKEN.name());
		assertThat(chain.getRequest()).isNull();
	}

	@Test
	void doFilterInternal_rejectsIllegalArgumentToken() throws Exception {
		when(firebaseAuth.verifyIdToken("", true)).thenThrow(new IllegalArgumentException("empty token"));

		MockHttpServletRequest request = apiRequest("GET", "/api/auth/me");
		request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer ");
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();

		filter.doFilter(request, response, chain);

		assertThat(response.getStatus()).isEqualTo(401);
		assertThat(response.getContentAsString()).contains(ErrorCode.INVALID_TOKEN.name());
	}

	@Test
	void doFilterInternal_attachesAuthenticatedUserAndContinuesFilterChain() throws Exception {
		FirebaseToken token = mock(FirebaseToken.class);
		when(token.getUid()).thenReturn("uid-42");
		when(token.getEmail()).thenReturn("climber@example.com");
		when(token.getName()).thenReturn("Climber");
		when(token.getPicture()).thenReturn("https://cdn.example.com/avatar.png");
		when(token.isEmailVerified()).thenReturn(true);
		when(token.getClaims()).thenReturn(Map.of("firebase", Map.of("sign_in_provider", "password")));
		when(firebaseAuth.verifyIdToken("valid-token", true)).thenReturn(token);

		MockHttpServletRequest request = apiRequest("GET", "/api/auth/me");
		request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer valid-token");
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();

		filter.doFilter(request, response, chain);

		verify(firebaseAuth).verifyIdToken("valid-token", true);
		assertThat(chain.getRequest()).isSameAs(request);
		Object attr = request.getAttribute(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE);
		assertThat(attr).isInstanceOfSatisfying(AuthenticatedFirebaseUser.class, user -> {
			assertThat(user.firebaseUid()).isEqualTo("uid-42");
			assertThat(user.email()).isEqualTo("climber@example.com");
			assertThat(user.signedInWithPassword()).isTrue();
		});
	}
}
