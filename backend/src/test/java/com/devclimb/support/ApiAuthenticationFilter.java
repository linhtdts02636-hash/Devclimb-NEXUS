package com.devclimb.support;

import com.devclimb.common.security.FirebaseAuthenticationFilter;
import com.google.firebase.auth.FirebaseAuth;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Wrapper của FirebaseAuthenticationFilter dùng CHỈ trong test.
 *
 * Vấn đề: trong MockMvc, servletPath mặc định là "" (chuỗi rỗng), nên
 * FirebaseAuthenticationFilter coi request là public path và tự bỏ qua (không chạy),
 * dẫn đến không kiểm tra được 401 MISSING_TOKEN.
 *
 * Lớp này ghi đè shouldNotFilter() trả về false để filter LUÔN chạy trong môi trường
 * MockMvc, từ đó kiểm tra được header Authorization và gán request attribute
 * authenticatedFirebaseUser như運 hành thực tế.
 *
 * Không được dùng trong production (chỉ dùng trong src/test).
 */
public final class ApiAuthenticationFilter extends FirebaseAuthenticationFilter {

	public ApiAuthenticationFilter(FirebaseAuth firebaseAuth) {
		super(firebaseAuth);
	}

	// Buộc filter luôn chạy, không bao giờ bỏ qua request (ngay cả servletPath rỗng).
	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return false;
	}
}
