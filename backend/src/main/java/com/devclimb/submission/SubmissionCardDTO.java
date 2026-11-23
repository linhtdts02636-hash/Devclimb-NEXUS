package com.devclimb.submission;

import java.time.Instant;

// DTO gọn cho SubmissionCard ở frontend, không lộ các khoá (subm_id, puzz_id, user_id).
public record SubmissionCardDTO(
		SubmissionStatus status,
		Integer time,
		Instant submittedAt,
		String code) {
}
