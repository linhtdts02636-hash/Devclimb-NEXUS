package com.devclimb.home;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.devclimb.home.RecommendationModels.ScoredCandidate;
import com.devclimb.home.WeightedSampler.SampleResult;

// Kiểm thử đơn vị bộ lấy mẫu ngẫu nhiên có trọng số WeightedSampler (LI-U-02).
@Tag("unit")
class WeightedSamplerTest {

	private final WeightedSampler sampler = new WeightedSampler();

	@Test
	void rankAndSort_isDeterministicForSameSeedAndType() {
		// Cùng seed và loại nội dung phải cho ra thứ tự và bộ điểm trace giống hệt nhau để tái lập khi phân trang.
		List<ScoredCandidate<String>> candidates = List.of(
				new ScoredCandidate<>(1, "A", 0.2, List.of()),
				new ScoredCandidate<>(2, "B", 0.9, List.of()),
				new ScoredCandidate<>(3, "C", 0.5, List.of()));

		SampleResult<String> first = sampler.rankAndSort("seed-123", "post", candidates, true);
		SampleResult<String> second = sampler.rankAndSort("seed-123", "post", candidates, true);

		assertThat(first.rankedItems()).containsExactlyElementsOf(second.rankedItems());
		assertThat(first.trace()).isEqualTo(second.trace());
		assertThat(first.trace().candidateCount()).isEqualTo(3);
		assertThat(first.trace().weightTotal()).isEqualTo(150.0);
		assertThat(first.trace().ranked()).hasSize(3);
		assertThat(first.trace().ranked().get(0).rank()).isEqualTo(1);
	}

	@Test
	void rankAndSort_favorsHigherScoreAndHandlesZeroScoreAndNoTrace() {
		ScoredCandidate<String> high = new ScoredCandidate<>(10, "high", 10.0, List.of());
		ScoredCandidate<String> low = new ScoredCandidate<>(20, "low", 0.05, List.of());
		ScoredCandidate<String> zero = new ScoredCandidate<>(30, "zero", 0.0, List.of());

		int highFirstCount = 0;
		for (int i = 0; i < 40; i++) {
			SampleResult<String> result = sampler.rankAndSort("s-" + i, "puzzle", List.of(zero, low, high), false);
			// Ứng viên score = 0 luôn có k = 0 nên phải đứng cuối; includeTrace = false không sinh trace.
			assertThat(result.trace()).isNull();
			assertThat(result.rankedItems().getLast()).isEqualTo("zero");
			if ("high".equals(result.rankedItems().getFirst())) {
				highFirstCount++;
			}
		}

		assertThat(highFirstCount).isGreaterThan(30);
	}

	@Test
	void rankAndSort_handlesEmptyCandidates() {
		SampleResult<String> empty = sampler.rankAndSort("seed-empty", "community", List.of(), true);

		assertThat(empty.rankedItems()).isEmpty();
		assertThat(empty.trace().candidateCount()).isZero();
		assertThat(empty.trace().weightTotal()).isEqualTo(140.0);
		assertThat(empty.trace().ranked()).isEmpty();
	}
}
