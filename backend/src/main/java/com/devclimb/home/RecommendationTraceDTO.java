package com.devclimb.home;

import java.util.List;
import java.util.Map;

// Dữ liệu giải thích điểm xếp hạng (Clear-glass) chỉ trả về khi request bật debug=true.
public record RecommendationTraceDTO(
		String seed,
		long generatedAtMs,
		Map<String, TypeTraceDTO> types) {

	public record TypeTraceDTO(
			int candidateCount,
			double weightTotal,
			List<CandidateTraceDTO> ranked) {
	}

	public record CandidateTraceDTO(
			int id,
			int rank,
			double score,
			double u,
			double k,
			List<FeatureScoreDTO> features) {
	}

	public record FeatureScoreDTO(
			String key,
			String label,
			String method,
			String formula,
			String rawDisplay,
			double weight,
			double raw,
			double normalized,
			double weighted) {
	}
}
