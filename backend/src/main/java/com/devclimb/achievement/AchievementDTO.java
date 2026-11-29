package com.devclimb.achievement;

public record AchievementDTO(
		Integer id,
		String name,
		String content,
		String image) {

	public static AchievementDTO from(Achievement achievement) {
		return new AchievementDTO(
				achievement.getId(),
				achievement.getName(),
				achievement.getContent(),
				achievement.getImage());
	}
}
