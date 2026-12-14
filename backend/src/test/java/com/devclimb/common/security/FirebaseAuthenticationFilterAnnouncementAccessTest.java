package com.devclimb.common.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import com.google.firebase.auth.FirebaseAuth;

// Chỉ các GET công khai của announcement được bỏ qua filter; mọi method ghi và path khác vẫn bắt buộc token.
class FirebaseAuthenticationFilterAnnouncementAccessTest {

	private FirebaseAuthenticationFilter filter;

	@BeforeEach
	void setUp() {
		filter = new FirebaseAuthenticationFilter(mock(FirebaseAuth.class));
	}

	private boolean shouldSkip(String method, String servletPath) {
		MockHttpServletRequest request = new MockHttpServletRequest(method, servletPath);
		request.setServletPath(servletPath);
		return filter.shouldNotFilter(request);
	}

	@Test
	void publicAnnouncementReadsBypassAuthentication() {
		assertThat(shouldSkip("GET", "/api/announcements")).isTrue();
		assertThat(shouldSkip("GET", "/api/announcements/")).isTrue();
		assertThat(shouldSkip("GET", "/api/announcements/ribbon")).isTrue();
		assertThat(shouldSkip("GET", "/api/announcements/12")).isTrue();
		assertThat(shouldSkip("GET", "/api/announcements/12/")).isTrue();
	}

	@Test
	void announcementWritesStillRequireAuthentication() {
		assertThat(shouldSkip("POST", "/api/announcements")).isFalse();
		assertThat(shouldSkip("PUT", "/api/announcements/12")).isFalse();
		assertThat(shouldSkip("PATCH", "/api/announcements/12/pin")).isFalse();
		assertThat(shouldSkip("PATCH", "/api/announcements/12/unpin")).isFalse();
	}

	@Test
	void adminManagePathsStillRequireAuthentication() {
		assertThat(shouldSkip("GET", "/api/announcements/manage")).isFalse();
		assertThat(shouldSkip("GET", "/api/announcements/manage/12")).isFalse();
	}

	@Test
	void nonAnnouncementAndMalformedPathsStillRequireAuthentication() {
		assertThat(shouldSkip("GET", "/api/admin/statistics")).isFalse();
		assertThat(shouldSkip("GET", "/api/announcements/abc")).isFalse();
		assertThat(shouldSkip("GET", "/api/announcements/12/extra")).isFalse();
	}

	@Test
	void optionsRequestsRemainPublicForCorsPreflight() {
		assertThat(shouldSkip("OPTIONS", "/api/announcements")).isTrue();
	}
}
