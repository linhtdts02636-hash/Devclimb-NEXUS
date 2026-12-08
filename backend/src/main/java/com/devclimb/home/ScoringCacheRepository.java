package com.devclimb.home;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

// Truy vấn bản ghi mới nhất từ bảng cache theo thứ tự thời gian tạo giảm dần.
public interface ScoringCacheRepository extends JpaRepository<ScoringCache, Integer> {

	Optional<ScoringCache> findTopByOrderByCreatedAtDescIdDesc();
}
