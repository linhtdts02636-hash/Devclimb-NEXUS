package com.devclimb.admin;

import java.time.Instant;

import com.devclimb.appeal.AppealStatus;

// banned: tài khoản (hoặc cộng đồng) của cảnh cáo đang bị khoá, tức duyệt kháng cáo sẽ gỡ khoá.
public record AdminAppealDTO(Integer id, AppealStatus status, String content, Instant createdAt, Instant reviewedAt,
		Integer appellantId, String appellantName, Integer warnId, ViolationType warnType, String warnReason,
		Instant warnedAt, Integer communityId, String communityName, boolean banned) {
}
