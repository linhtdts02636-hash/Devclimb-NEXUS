package com.devclimb.common.security;

import java.io.IOException;
import java.util.Map;
import java.util.regex.Pattern;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

import com.devclimb.common.exception.ErrorCode;
import com.devclimb.maintenance.MaintenanceService;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseToken;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

public class FirebaseAuthenticationFilter extends OncePerRequestFilter {

	public static final String AUTHENTICATED_USER_ATTRIBUTE = "authenticatedFirebaseUser";

	private static final String PUBLIC_SUBMISSION_PATH = ""; // For testing, if you don't want to go through auth to test an API, put it here
	// Công cụ triển khai kiểm tra sức khoẻ không có token Firebase; chỉ nhánh health được mở, các endpoint actuator khác vẫn cần token.
	private static final String HEALTH_PATH_PREFIX = "/actuator/health";
	private static final String BEARER_PREFIX = "Bearer ";
	private static final boolean CHECK_REVOKED = true;
	private static final String FIREBASE_CLAIM = "firebase";
	private static final String SIGN_IN_PROVIDER_CLAIM = "sign_in_provider";
	// Endpoint chi tiết announcement là public; dùng regex để chỉ mở dạng /api/announcements/{id}.
	private static final Pattern PUBLIC_ANNOUNCEMENT_DETAIL_PATH = Pattern.compile("/api/announcements/\\d+/?");

	private static final String MAINTENANCE_STATUS_PATH = "/api/maintenance";
	private static final String RETRY_AFTER_SECONDS = "60";

	private final FirebaseAuth firebaseAuth;
	// Null nghĩa là không có chế độ bảo trì (test chỉ cần kiểm tra xác thực dùng constructor một tham số).
	private final MaintenanceService maintenanceService;

	public FirebaseAuthenticationFilter(FirebaseAuth firebaseAuth) {
		this(firebaseAuth, null);
	}

	public FirebaseAuthenticationFilter(FirebaseAuth firebaseAuth, MaintenanceService maintenanceService) {
		this.firebaseAuth = firebaseAuth;
		this.maintenanceService = maintenanceService;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		String servletPath = request.getServletPath();
		return HttpMethod.OPTIONS.matches(request.getMethod())
				|| servletPath.startsWith(HEALTH_PATH_PREFIX)
				|| PUBLIC_SUBMISSION_PATH.equals(servletPath)
				|| (PUBLIC_SUBMISSION_PATH + "/").equals(servletPath)
				|| isPublicAnnouncementRead(request, servletPath)
				|| isMaintenanceStatusRead(request, servletPath);
	}

	// Trang bảo trì phải hỏi được trạng thái khi chưa đăng nhập; chỉ mở GET, PUT của admin vẫn cần token.
	private boolean isMaintenanceStatusRead(HttpServletRequest request, String servletPath) {
		return HttpMethod.GET.matches(request.getMethod())
				&& (MAINTENANCE_STATUS_PATH.equals(servletPath) || (MAINTENANCE_STATUS_PATH + "/").equals(servletPath));
	}

	// Chỉ mở công khai các GET của announcement; POST/PUT/PATCH/DELETE vẫn phải qua xác thực Firebase.
	private boolean isPublicAnnouncementRead(HttpServletRequest request, String servletPath) {
		if (!HttpMethod.GET.matches(request.getMethod())) {
			return false;
		}
		return "/api/announcements".equals(servletPath)
				|| "/api/announcements/".equals(servletPath)
				|| "/api/announcements/ribbon".equals(servletPath)
				|| "/api/announcements/ribbon/".equals(servletPath)
				|| PUBLIC_ANNOUNCEMENT_DETAIL_PATH.matcher(servletPath).matches();
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {
		String authorizationHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (authorizationHeader == null || !authorizationHeader.startsWith(BEARER_PREFIX)) {
			reject(response, ErrorCode.MISSING_TOKEN);
			return;
		}

		AuthenticatedFirebaseUser authenticatedUser;
		try {
			String idToken = authorizationHeader.substring(BEARER_PREFIX.length());
			FirebaseToken verifiedToken = firebaseAuth.verifyIdToken(idToken, CHECK_REVOKED);
			authenticatedUser = toAuthenticatedUser(verifiedToken);
			request.setAttribute(AUTHENTICATED_USER_ATTRIBUTE, authenticatedUser);
		} catch (FirebaseAuthException exception) {
			logger.warn("Rejected Firebase token: " + exception.getAuthErrorCode());
			reject(response, ErrorCode.INVALID_TOKEN);
			return;
		} catch (IllegalArgumentException exception) {
			reject(response, ErrorCode.INVALID_TOKEN);
			return;
		}

		if (maintenanceService != null && maintenanceService.blocks(authenticatedUser)) {
			response.setHeader(HttpHeaders.RETRY_AFTER, RETRY_AFTER_SECONDS);
			reject(response, ErrorCode.MAINTENANCE_MODE);
			return;
		}

		filterChain.doFilter(request, response);
	}

	private AuthenticatedFirebaseUser toAuthenticatedUser(FirebaseToken token) {
		return new AuthenticatedFirebaseUser(
				token.getUid(),
				token.getEmail(),
				token.getName(),
				token.getPicture(),
				token.isEmailVerified(),
				readSignInProvider(token));
	}

	private String readSignInProvider(FirebaseToken token) {
		Object firebaseClaim = token.getClaims().get(FIREBASE_CLAIM);
		if (firebaseClaim instanceof Map<?, ?> firebaseClaimValues) {
			return String.valueOf(firebaseClaimValues.get(SIGN_IN_PROVIDER_CLAIM));
		}
		return null;
	}

	private void reject(HttpServletResponse response, ErrorCode errorCode) throws IOException {
		response.setStatus(errorCode.getHttpStatus().value());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		response.getWriter().write("{\"code\":\"" + errorCode.name() + "\",\"message\":\"" + errorCode.getMessage() + "\"}");
	}
}
