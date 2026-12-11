package com.devclimb.support;

import org.junit.jupiter.api.Tag;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.util.Map;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.filter.OncePerRequestFilter;

import com.devclimb.common.security.FirebaseAuthenticationFilter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;

// Dùng chung cho các @WebMvcTest: đăng ký đúng FirebaseAuthenticationFilter của ứng dụng (lát cắt WebMvc không nạp
// FirebaseConfiguration) trên một FirebaseAuth giả, để kiểm tra luôn đường 401 của filter chứ không bỏ qua nó.
@Tag("controller")
public final class WebMvcSupport {

	public static final String VALID_TOKEN = "valid-token";
	public static final String EXPIRED_TOKEN = "expired-token";
	public static final String BEARER_VALID = "Bearer " + VALID_TOKEN;
	public static final String BEARER_EXPIRED = "Bearer " + EXPIRED_TOKEN;

	private WebMvcSupport() {
	}

	@TestConfiguration
	public static class FirebaseFilterConfiguration {

		@Bean
		public FirebaseAuth firebaseAuth() {
			return mock(FirebaseAuth.class);
		}
	}

	// MockMvc dựng thủ công với đúng FirebaseAuthenticationFilter của ứng dụng trên /api/*; không dựa vào việc lát cắt
	// WebMvc tự đăng ký filter nên 401 luôn đến từ filter thật. MockMvc để servletPath rỗng, còn filter thật bỏ qua
	// đường dẫn rỗng, nên một filter đứng trước gán servletPath = đường dẫn yêu cầu như container servlet làm.
	public static MockMvc mockMvcWithFirebaseFilter(WebApplicationContext context, FirebaseAuth firebaseAuth) {
		OncePerRequestFilter servletPathFilter = new OncePerRequestFilter() {
			@Override
			protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
					FilterChain chain) throws ServletException, IOException {
				chain.doFilter(new HttpServletRequestWrapper(request) {
					@Override
					public String getServletPath() {
						return request.getRequestURI();
					}
				}, response);
			}
		};
		return MockMvcBuilders.webAppContextSetup(context)
				.addFilters(servletPathFilter, new FirebaseAuthenticationFilter(firebaseAuth)).build();
	}

	// Token hợp lệ được xác minh thành người dùng firebase-uid; token hết hạn bị FirebaseAuth từ chối.
	public static void acceptValidTokenAndRejectExpiredOne(FirebaseAuth firebaseAuth) {
		reset(firebaseAuth);
		try {
			FirebaseToken token = mock(FirebaseToken.class);
			when(token.getUid()).thenReturn("firebase-uid");
			when(token.getEmail()).thenReturn("user@example.com");
			when(token.getName()).thenReturn("User");
			when(token.isEmailVerified()).thenReturn(true);
			when(token.getClaims()).thenReturn(Map.of("firebase", Map.of("sign_in_provider", "password")));
			when(firebaseAuth.verifyIdToken(eq(VALID_TOKEN), anyBoolean())).thenReturn(token);
			when(firebaseAuth.verifyIdToken(eq(EXPIRED_TOKEN), anyBoolean()))
					.thenThrow(mock(FirebaseAuthException.class));
			when(firebaseAuth.verifyIdToken(anyString())).thenReturn(token);
		} catch (FirebaseAuthException exception) {
			throw new IllegalStateException(exception);
		}
	}

	public static String authorizationHeaderName() {
		return HttpHeaders.AUTHORIZATION;
	}
}
