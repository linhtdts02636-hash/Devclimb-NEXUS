package com.devclimb.admin;

import java.time.Instant;

public record AdminWarnDTO(Integer id, ViolationType type, String reason, boolean active, Instant startDate,
		Instant endDate, String warnerName) {
}
