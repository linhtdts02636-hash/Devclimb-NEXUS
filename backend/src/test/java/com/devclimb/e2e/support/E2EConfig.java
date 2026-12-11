package com.devclimb.e2e.support;

import org.testng.SkipException;

/**
 * Cấu hình cho bộ kiểm thử E2E (Selenium + TestNG).
 *
 * Mọi giá trị đọc từ biến môi trường để không hard-code tài khoản/cộng đồng thật
 * vào source code. Khi thiếu cấu hình bắt buộc, test được SKIP (không FAIL) để
 * suite không bị đỏ trên máy chưa dựng môi trường E2E.
 *
 * Các biến môi trường cần đặt trước khi chạy:
 *   E2E_BASE_URL      : địa chỉ frontend Vite (mặc định http://localhost:5173)
 *   E2E_EMAIL         : email tài khoản Firebase dùng cho luồng thành viên
 *   E2E_PASSWORD      : mật khẩu tài khoản trên
 *   E2E_COMMUNITY     : slug cộng đồng dùng test (VD: "devclimb")
 *   E2E_ADMIN_EMAIL   : email tài khoản platform admin (chỉ cần cho HU-E2E-02)
 *   E2E_ADMIN_PASSWORD: mật khẩu tài khoản admin trên
 */
public final class E2EConfig {

	// Địa chỉ frontend đang chạy (Vite dev server).
	public static final String BASE_URL = env("E2E_BASE_URL", "http://localhost:5173");

	// Tài khoản thành viên thường dùng cho luồng Post + Reaction (HU-E2E-01).
	public static final String EMAIL = env("E2E_EMAIL", null);
	public static final String PASSWORD = env("E2E_PASSWORD", null);

	// Slug của cộng đồng dùng để test (cả HU-E2E-01 và HU-E2E-02 đều cần).
	public static final String COMMUNITY = env("E2E_COMMUNITY", null);

	// Tài khoản platform admin dùng cho dashboard thống kê (HU-E2E-02).
	public static final String ADMIN_EMAIL = env("E2E_ADMIN_EMAIL", null);
	public static final String ADMIN_PASSWORD = env("E2E_ADMIN_PASSWORD", null);

	// Hai tài khoản cho luồng cần hai người cùng lúc (KH-E2E-01, KH-E2E-02): A tạo cộng đồng, B tham gia.
	public static final String A_EMAIL = env("E2E_A_EMAIL", null);
	public static final String A_PASSWORD = env("E2E_A_PASSWORD", null);
	public static final String B_EMAIL = env("E2E_B_EMAIL", null);
	public static final String B_PASSWORD = env("E2E_B_PASSWORD", null);

	// Chống khởi tạo thể hiện của class tiện ích.
	private E2EConfig() {
	}

	// Đọc biến môi trường, trả về giá trị mặc định nếu không có.
	private static String env(String name, String fallback) {
		String value = System.getenv(name);
		return value != null && !value.isBlank() ? value : fallback;
	}

	/**
	 * Ném SkipException nếu thiếu bất kỳ biến nào trong danh sách,
	 * để TestNG đánh dấu test là SKIPPED thay vì FAIL.
	 */
	public static void require(String... names) {
		for (String name : names) {
			if (env(name, null) == null) {
				throw new SkipException(
						"Bỏ qua E2E: thiếu biến môi trường " + name
								+ ". Hãy đặt cấu hình E2E_* theo hướng dẫn trong class E2EConfig.");
			}
		}
	}
}
