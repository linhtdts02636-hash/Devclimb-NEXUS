package com.devclimb.user;

import java.util.List;

import com.devclimb.contest.ContestDTO;

public record UserContestPageDTO(
		List<ContestDTO> contests,
		long totalCount,
		boolean hasMore) {
}
