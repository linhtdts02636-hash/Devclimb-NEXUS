package com.devclimb.achievement;

import java.time.Instant;

public interface UserAchievementView {

	Integer getId();

	String getName();

	String getContent();

	String getContest();

	Instant getAwardedAt();

	String getImage();
}
