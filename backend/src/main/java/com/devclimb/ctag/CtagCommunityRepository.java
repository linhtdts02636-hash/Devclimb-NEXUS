package com.devclimb.ctag;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CtagCommunityRepository extends JpaRepository<CtagCommunity, CtagCommunityId> {

	// Xóa bằng bulk query để Hibernate không xếp insert trước delete khi thay tag.
	@Modifying(flushAutomatically = true)
	@Query(value = "DELETE FROM ctag_community WHERE comm_id = :communityId", nativeQuery = true)
	void deleteByIdCommunityId(@Param("communityId") Integer communityId);

	// Tên tag của nhiều community trong một query (trang khám phá), mỗi hàng là (comm_id, ctag_name).
	@Query(value = """
			SELECT cc.comm_id, t.ctag_name FROM ctag_community cc JOIN ctag t ON t.ctag_id = cc.ctag_id
			WHERE cc.comm_id IN (:communityIds) ORDER BY t.ctag_name
			""", nativeQuery = true)
	List<Object[]> findTagNamesOf(@Param("communityIds") List<Integer> communityIds);

	// Tag của một community kèm số community đang dùng tag đó (usage toàn hệ thống).
	@Query(value = """
			SELECT c.ctag_id, c.ctag_name,
				(SELECT COUNT(*) FROM ctag_community all_links WHERE all_links.ctag_id = c.ctag_id)
			FROM ctag c
			JOIN ctag_community own_link ON own_link.ctag_id = c.ctag_id AND own_link.comm_id = :communityId
			ORDER BY (SELECT COUNT(*) FROM ctag_community all_links WHERE all_links.ctag_id = c.ctag_id) DESC,
				c.ctag_name ASC
			""", nativeQuery = true)
	List<Object[]> findUsageOfCommunity(@Param("communityId") Integer communityId);
}
