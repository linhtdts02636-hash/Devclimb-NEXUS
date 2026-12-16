package com.devclimb.e2e.support;

import java.util.Map;

import org.testng.SkipException;

/**
 * Cấu hình cho bộ kiểm thử E2E (Selenium + TestNG).
 *
 * Mỗi giá trị đọc từ biến môi trường trước; không đặt thì dùng bộ tài khoản và cộng đồng cố
 * định của nhóm (xem DEFAULT_VALUES), nên ai clone về cũng chạy được mà không cần tự tạo.
 * Khi vẫn thiếu cấu hình bắt buộc, test được SKIP (không FAIL).
 *
 * Các biến môi trường có thể đặt để ghi đè:
 *   E2E_BASE_URL      : địa chỉ frontend Vite (mặc định http://localhost:5173)
 *   E2E_EMAIL         : email tài khoản Firebase dùng cho luồng thành viên
 *   E2E_PASSWORD      : mật khẩu tài khoản trên
 *   E2E_COMMUNITY     : slug cộng đồng dùng test (VD: "devclimb")
 *   E2E_ADMIN_EMAIL   : email tài khoản platform admin (chỉ cần cho HU-E2E-02)
 *   E2E_ADMIN_PASSWORD: mật khẩu tài khoản admin trên
 */
public final class E2EConfig {

	// Tài khoản và cộng đồng cố định trên Firebase và DB thật, tạo bằng script ngoài repo (make_e2e_accounts.py).
	// Mật khẩu để thẳng ở đây theo quyết định của nhóm: ai đọc được repo đều đăng nhập được các tài khoản này.
	// Đừng dùng các tài khoản này cho việc khác và đừng xoá cộng đồng e2e-nexus.
	private static final Map<String, String> DEFAULT_VALUES = Map.ofEntries(
			Map.entry("E2E_BASE_URL", "http://localhost:5173"),
			Map.entry("E2E_EMAIL", "e2e.member@example.com"),
			Map.entry("E2E_PASSWORD", "DevClimbE2e#2026"),
			Map.entry("E2E_COMMUNITY", "e2e-nexus"),
			Map.entry("E2E_ADMIN_EMAIL", "e2e.admin@example.com"),
			Map.entry("E2E_ADMIN_PASSWORD", "DevClimbE2e#2026"),
			Map.entry("E2E_A_EMAIL", "e2e.a@example.com"),
			Map.entry("E2E_A_PASSWORD", "DevClimbE2e#2026"),
			Map.entry("E2E_B_EMAIL", "e2e.b@example.com"),
			Map.entry("E2E_B_PASSWORD", "DevClimbE2e#2026"));

	// Địa chỉ frontend đang chạy (Vite dev server).
	public static final String BASE_URL = env("E2E_BASE_URL");

	// Tài khoản thành viên thường dùng cho luồng Post + Reaction (HU-E2E-01).
	public static final String EMAIL = env("E2E_EMAIL");
	public static final String PASSWORD = env("E2E_PASSWORD");

	// Slug của cộng đồng dùng để test (cả HU-E2E-01 và HU-E2E-02 đều cần).
	public static final String COMMUNITY = env("E2E_COMMUNITY");

	// Tài khoản platform admin dùng cho dashboard thống kê (HU-E2E-02).
	public static final String ADMIN_EMAIL = env("E2E_ADMIN_EMAIL");
	public static final String ADMIN_PASSWORD = env("E2E_ADMIN_PASSWORD");

	// Hai tài khoản cho luồng cần hai người cùng lúc (KH-E2E-01, KH-E2E-02): A tạo cộng đồng, B tham gia.
	public static final String A_EMAIL = env("E2E_A_EMAIL");
	public static final String A_PASSWORD = env("E2E_A_PASSWORD");
	public static final String B_EMAIL = env("E2E_B_EMAIL");
	public static final String B_PASSWORD = env("E2E_B_PASSWORD");

	// Chống khởi tạo thể hiện của class tiện ích.
	private E2EConfig() {
	}

	// Đọc biến môi trường, trả về giá trị cố định của nhóm nếu không đặt.
	private static String env(String name) {
		String value = System.getenv(name);
		return value != null && !value.isBlank() ? value : DEFAULT_VALUES.get(name);
	}

	/**
	 * Ném SkipException nếu thiếu bất kỳ biến nào trong danh sách,
	 * để TestNG đánh dấu test là SKIPPED thay vì FAIL.
	 */
	public static void require(String... names) {
		for (String name : names) {
			if (env(name) == null) {
				throw new SkipException(
						"Bỏ qua E2E: thiếu biến môi trường " + name
								+ ". Hãy đặt cấu hình E2E_* theo hướng dẫn trong class E2EConfig.");
			}
		}
	}
}
