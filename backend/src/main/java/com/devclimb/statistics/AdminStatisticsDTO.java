package com.devclimb.statistics;

import java.util.List;

// JSON trả về cho dashboard admin.
// `total` và các breakdown là all-time; chỉ `newInRange` phụ thuộc khoảng ngày from/to.
public record AdminStatisticsDTO(
		RangeDTO range,
		UsersDTO users,
		CommunitiesDTO communities,
		PostsDTO posts,
		PuzzlesDTO puzzles) {

	public record RangeDTO(String from, String to, String timezone) {
	}

	public record UsersDTO(long total, long newInRange, long active, long locked) {
	}

	public record CommunitiesDTO(long total, long newInRange, List<BreakdownItemDTO> byVisibility) {
	}

	public record PostsDTO(long total, long newInRange) {
	}

	public record PuzzlesDTO(
			long total,
			long newInRange,
			List<BreakdownItemDTO> byDifficulty,
			SubmissionsDTO submissions) {
	}

	// label là mã cố định (PUBLIC/PRIVATE/EASY/MEDIUM/HARD), frontend map sang chữ hiển thị.
	public record BreakdownItemDTO(String label, long count) {
	}

	// successRate nằm trong khoảng 0..1; frontend tự format thành phần trăm.
	public record SubmissionsDTO(long total, long successful, double successRate) {
	}
}
