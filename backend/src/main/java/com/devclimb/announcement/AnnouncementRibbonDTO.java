package com.devclimb.announcement;

import java.time.Instant;

// Payload nhẹ cho ribbon: đủ để hiển thị xoay vòng và điều hướng tới popup chi tiết.
public record AnnouncementRibbonDTO(
		Integer id,
		String title,
		AnnouncementType type,
		Instant effectiveAt) {
}
