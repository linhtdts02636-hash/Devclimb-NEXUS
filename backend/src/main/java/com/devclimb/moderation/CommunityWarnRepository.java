package com.devclimb.moderation;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface CommunityWarnRepository extends JpaRepository<CommunityWarn, Integer> {

	// Cảnh cáo còn hiệu lực: chưa tới endDate.
	long countByCommunityIdAndUserIdAndEndDateAfter(Integer communityId, Integer userId, Instant now);

	List<CommunityWarn> findByCommunityIdAndEndDateAfterOrderByStartDateAsc(Integer communityId, Instant now);

	List<CommunityWarn> findByCommunityIdAndUserIdAndEndDateAfterOrderByStartDateDesc(Integer communityId,
			Integer userId, Instant now);
}
