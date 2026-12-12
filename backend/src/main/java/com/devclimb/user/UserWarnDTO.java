package com.devclimb.user;

import java.time.Instant;

// Dữ liệu cảnh cáo thống nhất cho trang cài đặt người dùng (gồm cảnh cáo hệ thống và cộng đồng).
public record UserWarnDTO(
		Integer id,
		String reason,
		String source,
		String issuedBy,
		String type,
		Instant issuedAt,
		Instant expiresAt,
		boolean active) {
}
