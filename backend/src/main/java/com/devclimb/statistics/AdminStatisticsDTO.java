package com.devclimb.statistics;

import java.util.List;

// JSON trả về cho dashboard admin.
// `total` và các breakdown là all-time; `newInRange` và `trend` phụ thuộc khoảng ngày from/to.
public record AdminStatisticsDTO(
		RangeDTO range,
		UsersDTO users,
		CommunitiesDTO communities,
		PostsDTO posts,
		PuzzlesDTO puzzles) {

	public record RangeDTO(String from, String to, String timezone) {
	}

	public record UsersDTO(long total, long newInRange, long active, long locked, TrendDTO trend) {
	}

	public record CommunitiesDTO(
			long total,
			long newInRange,
			List<BreakdownItemDTO> byVisibility,
			TrendDTO trend) {
	}

	public record PostsDTO(long total, long newInRange, TrendDTO trend) {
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
	// newInRange là số attempt trong range, trend là chuỗi ngày dùng cho sparkline/chart.
	public record SubmissionsDTO(
			long total,
			long successful,
			double successRate,
			long newInRange,
			TrendDTO trend) {
	}

	// changeRate là tỉ lệ 0..1 so với kỳ trước; null khi kỳ trước không có dữ liệu.
	// points luôn có đủ mọi ngày trong range, ngày không có dữ liệu được service điền count = 0.
	public record TrendDTO(long previousInRange, Double changeRate, List<TrendPointDTO> points) {
	}

	public record TrendPointDTO(String date, long count) {
	}
}
