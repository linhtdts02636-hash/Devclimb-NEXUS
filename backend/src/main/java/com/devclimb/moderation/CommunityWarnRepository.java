package com.devclimb.moderation;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.devclimb.user.UserWarnDTO;

public interface CommunityWarnRepository extends JpaRepository<CommunityWarn, Integer> {

	// Cảnh cáo còn hiệu lực: chưa tới endDate.
	long countByCommunityIdAndUserIdAndEndDateAfter(Integer communityId, Integer userId, Instant now);

	List<CommunityWarn> findByCommunityIdAndEndDateAfterOrderByStartDateAsc(Integer communityId, Instant now);

	List<CommunityWarn> findByCommunityIdAndUserIdAndEndDateAfterOrderByStartDateDesc(Integer communityId,
			Integer userId, Instant now);

	// Lịch sử cảnh cáo cộng đồng của chính người dùng (gồm cả hết hạn), dùng cho trang cài đặt.
	@Query("""
			select new com.devclimb.user.UserWarnDTO(
				w.id,
				w.content,
				concat('c/', c.name),
				a.name,
				'Community',
				w.startDate,
				w.endDate,
				(case when w.endDate > :now then true else false end)
			)
			from CommunityWarn w
			join Community c on c.id = w.communityId
			join User a on a.id = w.warnerId
			where w.userId = :userId
			order by w.startDate desc, w.id desc
			""")
	List<UserWarnDTO> findHistoryOfUser(@Param("userId") Integer userId, @Param("now") Instant now);
}
