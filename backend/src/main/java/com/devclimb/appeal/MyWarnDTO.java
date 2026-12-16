package com.devclimb.appeal;

import java.time.Instant;

import com.devclimb.admin.ViolationType;

// Một cảnh cáo còn hiệu lực của người xem. communityId null: cảnh cáo tài khoản; có giá trị: cảnh cáo cộng đồng của mình.
// banned: tài khoản (hoặc cộng đồng) đang bị khoá. appealStatus và appealContent null: chưa kháng cáo.
public record MyWarnDTO(Integer warnId, ViolationType type, String reason, Instant startDate, Instant endDate,
		Integer communityId, String communityName, boolean banned, boolean canAppeal, AppealStatus appealStatus,
		String appealContent) {
}
