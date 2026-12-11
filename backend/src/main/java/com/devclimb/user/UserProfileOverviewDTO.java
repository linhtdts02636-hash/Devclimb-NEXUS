package com.devclimb.user;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import com.devclimb.puzzle.PuzzleDTO;

public record UserProfileOverviewDTO(
		OverviewStatsDTO stats,
		List<Integer> availableYears,
		List<HeatmapEntryDTO> heatmap,
		List<PuzzleDTO> recentPuzzles,
		List<BreakdownItemDTO> languages,
		List<BreakdownItemDTO> difficulties,
		List<TagCountDTO> mostSolvedTags,
		List<UserAchievementDTO> achievements) {

	public record OverviewStatsDTO(
			long solvedPuzzles,
			String solvedBreakdown,
			long contestsEntered,
			long acceptedRuns,
			long totalRuns,
			String acceptanceRate,
			int streakDays,
			int longestStreakDays) {
	}

	public record HeatmapEntryDTO(LocalDate date, long count) {
	}

	public record BreakdownItemDTO(String label, long count, String color) {
	}

	public record TagCountDTO(String label, long count) {
	}

	public record UserAchievementDTO(
			Integer id,
			String name,
			String content,
			String contest,
			Instant awardedAt,
			String image) {
	}
}
