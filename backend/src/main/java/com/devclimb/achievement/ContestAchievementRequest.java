package com.devclimb.achievement;

import jakarta.validation.constraints.Size;

public record ContestAchievementRequest(
		@Size(max = 40) String name,
		@Size(max = 80) String content,
		String image) {
}
