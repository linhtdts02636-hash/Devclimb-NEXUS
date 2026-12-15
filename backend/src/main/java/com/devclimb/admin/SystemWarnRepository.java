package com.devclimb.admin;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SystemWarnRepository extends JpaRepository<SystemWarn, Integer> {

	@Query("""
			select count(w) from SystemWarn w
			where w.warneeId = :userId and w.communityId is null and w.active = true and w.endDate > :now
			""")
	long countActiveOfUser(@Param("userId") Integer userId, @Param("now") Instant now);

	@Query("""
			select count(w) from SystemWarn w
			where w.communityId = :communityId and w.active = true and w.endDate > :now
			""")
	long countActiveOfCommunity(@Param("communityId") Integer communityId, @Param("now") Instant now);

	// Dòng mới nhất còn hiệu lực chính là lý do hiển thị cho người bị khoá.
	@Query("""
			select w.reason from SystemWarn w
			where w.warneeId = :userId and w.communityId is null and w.active = true
			order by w.startDate desc, w.id desc
			""")
	List<String> findActiveReasonsOfUser(@Param("userId") Integer userId);

	@Query("""
			select w.reason from SystemWarn w
			where w.communityId = :communityId and w.active = true
			order by w.startDate desc, w.id desc
			""")
	List<String> findActiveReasonsOfCommunity(@Param("communityId") Integer communityId);

	@Query("""
			select new com.devclimb.admin.AdminWarnDTO(w.id, w.type, w.reason,
				(case when w.active = true and w.endDate > :now then true else false end),
				w.startDate, w.endDate, a.name)
			from SystemWarn w join User a on a.id = w.warnerId
			where w.warneeId = :userId and w.communityId is null
			order by w.startDate desc, w.id desc
			""")
	List<AdminWarnDTO> findHistoryOfUser(@Param("userId") Integer userId, @Param("now") Instant now);

	@Query("""
			select new com.devclimb.admin.AdminWarnDTO(w.id, w.type, w.reason,
				(case when w.active = true and w.endDate > :now then true else false end),
				w.startDate, w.endDate, a.name)
			from SystemWarn w join User a on a.id = w.warnerId
			where w.communityId = :communityId
			order by w.startDate desc, w.id desc
			""")
	List<AdminWarnDTO> findHistoryOfCommunity(@Param("communityId") Integer communityId, @Param("now") Instant now);

	// Mọi cảnh cáo chưa bị vô hiệu của người nhận (cảnh cáo tài khoản lẫn cảnh cáo cộng đồng của mình), mới nhất trước.
	// Không lọc theo endDate: người đang bị khoá vẫn phải kháng cáo được cảnh cáo đã hết hạn.
	@Query("""
			select w from SystemWarn w
			where w.warneeId = :userId and w.active = true
			order by w.startDate desc, w.id desc
			""")
	List<SystemWarn> findActiveOfWarnee(@Param("userId") Integer userId);

	// Gỡ ban thì cảnh cáo cũ không còn được tính, để bộ đếm bắt đầu lại từ 0.
	@Modifying
	@Query("update SystemWarn w set w.active = false where w.warneeId = :userId and w.communityId is null and w.active = true")
	void deactivateAllOfUser(@Param("userId") Integer userId);

	@Modifying
	@Query("update SystemWarn w set w.active = false where w.communityId = :communityId and w.active = true")
	void deactivateAllOfCommunity(@Param("communityId") Integer communityId);

	default Optional<String> latestActiveReasonOfUser(Integer userId) {
		return findActiveReasonsOfUser(userId).stream().findFirst();
	}

	default Optional<String> latestActiveReasonOfCommunity(Integer communityId) {
		return findActiveReasonsOfCommunity(communityId).stream().findFirst();
	}
}
