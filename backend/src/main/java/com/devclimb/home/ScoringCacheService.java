package com.devclimb.home;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.devclimb.home.RecommendationModels.ScoringMaxes;
import com.devclimb.post.PostRepository;

// Quản lý cache ngưỡng tối đa toàn cục trong PostgreSQL với TTL 1 giờ để tránh quét toàn đồ thị mỗi request.
@Service
public class ScoringCacheService {

	static final Duration CACHE_TTL = Duration.ofHours(1);

	private final ScoringCacheRepository cacheRepository;
	private final Neo4jRecommendationRepository neo4jRepository;
	private final PostRepository postRepository;
	private final Object refreshLock = new Object();

	public ScoringCacheService(
			ScoringCacheRepository cacheRepository,
			Neo4jRecommendationRepository neo4jRepository,
			PostRepository postRepository) {
		this.cacheRepository = cacheRepository;
		this.neo4jRepository = neo4jRepository;
		this.postRepository = postRepository;
	}

	public record MaxSnapshot(
			ScoringMaxes maxes,
			long maxPuzzleComments) {
	}

	// Lấy bản ghi mới nhất nếu chưa quá 1 giờ; ngược lại tính lại từ Neo4j/Postgres và chèn dòng mới vào bảng cache.
	public MaxSnapshot getOrRefreshMaxes() {
		Instant cutoff = Instant.now().minus(CACHE_TTL);
		Optional<ScoringCache> latest = cacheRepository.findTopByOrderByCreatedAtDescIdDesc();
		if (isFresh(latest, cutoff)) {
			return toSnapshot(latest.get());
		}

		// Khóa đồng bộ khi hết hạn để tránh nhiều request đồng thời cùng quét lại Neo4j/PostgreSQL.
		synchronized (refreshLock) {
			Instant lockedCutoff = Instant.now().minus(CACHE_TTL);
			Optional<ScoringCache> rechecked = cacheRepository.findTopByOrderByCreatedAtDescIdDesc();
			if (isFresh(rechecked, lockedCutoff)) {
				return toSnapshot(rechecked.get());
			}

			ScoringMaxes freshMaxes = neo4jRepository.findScoringMaxes();
			long freshPuzzleComments = Math.max(1L, postRepository.findMaxPuzzlePostCount());
			ScoringCache saved = cacheRepository.save(new ScoringCache(freshMaxes, freshPuzzleComments, Instant.now()));
			return toSnapshot(saved);
		}
	}

	private static boolean isFresh(Optional<ScoringCache> entry, Instant cutoff) {
		return entry.isPresent() && entry.get().getCreatedAt().isAfter(cutoff);
	}

	private static MaxSnapshot toSnapshot(ScoringCache entry) {
		return new MaxSnapshot(entry.toScoringMaxes(), Math.max(1L, entry.getPuzzleCommentsMax()));
	}
}
