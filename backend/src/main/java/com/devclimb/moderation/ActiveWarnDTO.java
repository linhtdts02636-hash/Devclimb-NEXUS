package com.devclimb.moderation;

import java.time.Instant;

public record ActiveWarnDTO(Integer id, String content, Instant startDate, Instant endDate) {

	static ActiveWarnDTO of(CommunityWarn warn) {
		return new ActiveWarnDTO(warn.getId(), warn.getContent(), warn.getStartDate(), warn.getEndDate());
	}
}
