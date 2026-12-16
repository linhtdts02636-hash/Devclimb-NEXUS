package com.devclimb.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import com.devclimb.common.exception.ErrorCode;
import com.devclimb.maintenance.MaintenanceService;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;

@Tag("unit")
class FirebaseAuthenticationFilterMaintenanceTest {

	private MaintenanceService maintenanceService;
	private FirebaseAuthenticationFilter filter;

	@BeforeEach
	void setUp() throws Exception {
		FirebaseAuth firebaseAuth = mock(FirebaseAuth.class);
		maintenanceService = mock(MaintenanceService.class);
		filter = new FirebaseAuthenticationFilter(firebaseAuth, maintenanceService);

		FirebaseToken token = mock(FirebaseToken.class);
		when(token.getUid()).thenReturn("uid-42");
		when(token.getEmail()).thenReturn("climber@example.com");
		when(token.isEmailVerified()).thenReturn(true);
		when(token.getClaims()).thenReturn(Map.of());
		when(firebaseAuth.verifyIdToken("valid-token", true)).thenReturn(token);
	}

	private MockHttpServletRequest request(String method, String path) {
		MockHttpServletRequest request = new MockHttpServletRequest(method, path);
		request.setServletPath(path);
		request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer valid-token");
		return request;
	}

	@Test
	void blockedUserGets503WithRetryAfterAndRequestStops() throws Exception {
		when(maintenanceService.blocks(any())).thenReturn(true);
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();

		filter.doFilter(request("GET", "/api/puzzles"), response, chain);

		assertThat(response.getStatus()).isEqualTo(503);
		assertThat(response.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("60");
		assertThat(response.getContentAsString()).contains(ErrorCode.MAINTENANCE_MODE.name());
		assertThat(chain.getRequest()).isNull();
	}

	@Test
	void allowedUserContinuesTheChain() throws Exception {
		when(maintenanceService.blocks(any())).thenReturn(false);
		MockHttpServletResponse response = new MockHttpServletResponse();
		MockFilterChain chain = new MockFilterChain();

		filter.doFilter(request("GET", "/api/puzzles"), response, chain);

		assertThat(response.getStatus()).isEqualTo(200);
		assertThat(chain.getRequest()).isNotNull();
	}

	@Test
	void maintenanceStatusReadIsPublicButWriteIsNot() {
		assertThat(filter.shouldNotFilter(request("GET", "/api/maintenance"))).isTrue();
		assertThat(filter.shouldNotFilter(request("PUT", "/api/maintenance"))).isFalse();
		assertThat(filter.shouldNotFilter(request("PUT", "/api/admin/maintenance"))).isFalse();
		assertThat(filter.shouldNotFilter(request("GET", "/actuator/health/readiness"))).isTrue();
	}
}
