package com.devclimb.common.util;

import java.util.Locale;

// Dựng mẫu LIKE "chứa chuỗi" từ chữ người dùng gõ, thoát \, % và _ để chúng chỉ là ký tự thường.
public final class LikePattern {

	public static final int MAXIMUM_LENGTH = 100;

	private LikePattern() {
	}

	// Trả null khi chuỗi trống để bên gọi biết không cần lọc.
	public static String containing(String rawText) {
		if (rawText == null || rawText.isBlank()) {
			return null;
		}
		String cleaned = rawText.trim().toLowerCase(Locale.ROOT);
		if (cleaned.length() > MAXIMUM_LENGTH) {
			cleaned = cleaned.substring(0, MAXIMUM_LENGTH);
		}
		String escaped = cleaned.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
		return "%" + escaped + "%";
	}
}
