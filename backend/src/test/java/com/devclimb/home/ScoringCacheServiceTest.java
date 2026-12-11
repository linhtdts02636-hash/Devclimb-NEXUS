package com.devclimb.home;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.home.RecommendationModels.ScoringMaxes;
import com.devclimb.home.ScoringCacheService.MaxSnapshot;
import com.devclimb.post.PostRepository;

// Kiểm thử đơn vị dịch vụ cache ngưỡng chuẩn hóa ScoringCacheService (LI-U-03).
@ExtendWith(MockitoExtension.class)
@Tag("unit")
class ScoringCacheServiceTest {

	@Mock
	private ScoringCacheRepository cacheRepository;
	@Mock
	private Neo4jRecommendationRepository neo4jRepository;
	@Mock
	private PostRepository postRepository;

	private ScoringCacheService service;

	@BeforeEach
	void setUp() {
		service = new ScoringCacheService(cacheRepository, neo4jRepository, postRepository);
	}

	@Test
	void getOrRefreshMaxes_returnsCachedSnapshotWhenWithinTtl() {
		ScoringMaxes cachedMaxes = new ScoringMaxes(10L, 20L, 30L, 40L, 50L, 60L);
		ScoringCache freshEntry = new ScoringCache(cachedMaxes, 0L, Instant.now().minusSeconds(300));
		when(cacheRepository.findTopByOrderByCreatedAtDescIdDesc()).thenReturn(Optional.of(freshEntry));

		MaxSnapshot result = service.getOrRefreshMaxes();

		assertThat(result.maxes()).isEqualTo(cachedMaxes);
		// Giá trị puzzleCommentsMax luôn được kẹp tối thiểu >= 1 để tránh chia cho 0 khi logNorm.
		assertThat(result.maxPuzzleComments()).isEqualTo(1L);
		verify(neo4jRepository, never()).findScoringMaxes();
		verify(postRepository, never()).findMaxPuzzlePostCount();
		verify(cacheRepository, never()).save(any());
	}

	@Test
	void getOrRefreshMaxes_recomputesAndPersistsWhenCacheEmptyOrExpired() {
		// Khi bản ghi cache đã quá TTL 1 giờ, service phải truy vấn lại Neo4j/PostgreSQL và lưu snapshot mới.
		ScoringMaxes expiredMaxes = new ScoringMaxes(1L, 1L, 1L, 1L, 1L, 1L);
		ScoringCache expiredEntry = new ScoringCache(expiredMaxes, 2L, Instant.now().minusSeconds(7200));
		ScoringMaxes freshMaxes = new ScoringMaxes(100L, 50L, 80L, 40L, 30L, 200L);

		when(cacheRepository.findTopByOrderByCreatedAtDescIdDesc()).thenReturn(Optional.of(expiredEntry));
		when(neo4jRepository.findScoringMaxes()).thenReturn(freshMaxes);
		when(postRepository.findMaxPuzzlePostCount()).thenReturn(25L);
		when(cacheRepository.save(any(ScoringCache.class))).thenAnswer(inv -> inv.getArgument(0));

		MaxSnapshot result = service.getOrRefreshMaxes();

		assertThat(result.maxes()).isEqualTo(freshMaxes);
		assertThat(result.maxPuzzleComments()).isEqualTo(25L);
		verify(neo4jRepository).findScoringMaxes();
		verify(postRepository).findMaxPuzzlePostCount();
		verify(cacheRepository).save(any(ScoringCache.class));
	}
}
