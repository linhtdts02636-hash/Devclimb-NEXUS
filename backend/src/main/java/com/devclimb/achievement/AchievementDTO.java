package com.devclimb.achievement;

public record AchievementDTO(
		Integer id,
		String name,
		String content,
		String image,
		boolean earned) {

	public static AchievementDTO from(Achievement achievement) {
		return from(achievement, false);
	}

	public static AchievementDTO from(Achievement achievement, boolean earned) {
		return new AchievementDTO(
				achievement.getId(),
				achievement.getName(),
				achievement.getContent(),
				achievement.getImage(),
				earned);
	}
}
