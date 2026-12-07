package com.devclimb.home;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;

import org.springframework.stereotype.Component;

import com.devclimb.home.RecommendationModels.ScoredCandidate;
import com.devclimb.home.RecommendationTraceDTO.CandidateTraceDTO;
import com.devclimb.home.RecommendationTraceDTO.TypeTraceDTO;

// Sắp xếp ngẫu nhiên có trọng số không hoàn lại theo công thức k = u^(1 / score) từ seed.
@Component
public class WeightedSampler {

	public record SampleResult<T>(
			List<T> rankedItems,
			TypeTraceDTO trace) {
	}

	public <T> SampleResult<T> rankAndSort(
			String seed,
			String type,
			List<ScoredCandidate<T>> candidates,
			boolean includeTrace) {
		// Dùng seed kết hợp loại nội dung để mỗi nhóm có chuỗi ngẫu nhiên độc lập nhưng vẫn tái lập được.
		SplittableRandom random = new SplittableRandom(hashSeed(seed + ":" + type));
		List<RankedEntry<T>> entries = new ArrayList<>(candidates.size());

		for (ScoredCandidate<T> candidate : candidates) {
			// Giữ u trong khoảng (0, 1) để tránh log(0) hoặc 0^(1/score) làm mất thứ tự.
			double u = Math.max(1e-12, random.nextDouble());
			double k = candidate.score() > 0.0 ? Math.pow(u, 1.0 / candidate.score()) : 0.0;
			entries.add(new RankedEntry<>(candidate, u, k));
		}

		// Điểm ưu tiên cao hơn làm xác suất đứng đầu cao hơn nhưng vẫn giữ tính đa dạng giữa các phiên.
		entries.sort(Comparator
				.comparingDouble((RankedEntry<T> entry) -> entry.k).reversed()
				.thenComparingInt(entry -> entry.scored.id()));

		List<T> rankedItems = new ArrayList<>(entries.size());
		List<CandidateTraceDTO> traces = includeTrace ? new ArrayList<>(entries.size()) : List.of();
		for (int i = 0; i < entries.size(); i++) {
			RankedEntry<T> entry = entries.get(i);
			rankedItems.add(entry.scored.candidate());
			if (includeTrace) {
				traces.add(new CandidateTraceDTO(
						entry.scored.id(),
						i + 1,
						entry.scored.score(),
						entry.u,
						entry.k,
						entry.scored.features()));
			}
		}

		TypeTraceDTO typeTrace = includeTrace
				? new TypeTraceDTO(candidates.size(), RecommendationScorer.weightTotalFor(type), traces)
				: null;
		return new SampleResult<>(rankedItems, typeTrace);
	}

	private static long hashSeed(String input) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256")
					.digest(input.getBytes(StandardCharsets.UTF_8));
			return ByteBuffer.wrap(digest).getLong();
		} catch (NoSuchAlgorithmException ex) {
			return input.hashCode();
		}
	}

	private record RankedEntry<T>(
			ScoredCandidate<T> scored,
			double u,
			double k) {
	}
}
