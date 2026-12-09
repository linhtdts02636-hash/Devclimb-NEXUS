package com.devclimb.community;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommunityRepository extends JpaRepository<Community, Integer> {

	Optional<Community> findByNameAndActiveTrue(String name);

	Optional<Community> findByName(String name);

	boolean existsByName(String name);

	@Query("select count(c) from Community c where c.createdAt >= :from and c.createdAt < :to")
	long countCreatedBetween(@Param("from") Instant from, @Param("to") Instant to);

	// Dashboard chỉ chia community theo visibility PUBLIC/PRIVATE, không có trạng thái active.
	@Query("select count(c) from Community c where c.publicCommunity = true")
	long countPublic();

	@Query("select count(c) from Community c where c.publicCommunity = false")
	long countPrivate();

	// Một câu lệnh lấy cộng đồng, số thành viên và quan hệ của người xem; mỗi lần gọi tới Aiven tốn ~77 ms nên gộp lại.
	@Query("""
			select new com.devclimb.community.CommunityDTO(c.id, c.name, c.imageUrl, c.bannerUrl, c.shoutout,
				c.publicCommunity, (select count(m) from UserCommunity m where m.id.communityId = c.id and m.member = true),
				(case when uc.member = true then true else false end),
				(case when uc.owner = true then true else false end), c.createdAt,
				(case when uc.banned = true then true else false end), c.maxWarns)
			from Community c left join UserCommunity uc on uc.id.communityId = c.id and uc.id.userId = :userId
			where c.name = :name and c.active = true
			""")
	Optional<CommunityDTO> findViewableByName(@Param("name") String name, @Param("userId") Integer userId);

	// Tra cứu hàng loạt theo id (danh sách "Recent" của thanh bên lưu id nên vẫn đúng sau khi cộng đồng đổi tên).
	// Cộng đồng riêng tư mà người xem không phải thành viên bị loại, giống quy tắc của findViewableByName.
	@Query("""
			select new com.devclimb.community.CommunityDTO(c.id, c.name, c.imageUrl, c.bannerUrl, c.shoutout,
				c.publicCommunity, (select count(m) from UserCommunity m where m.id.communityId = c.id and m.member = true),
				(case when uc.member = true then true else false end),
				(case when uc.owner = true then true else false end), c.createdAt,
				(case when uc.banned = true then true else false end), c.maxWarns)
			from Community c left join UserCommunity uc on uc.id.communityId = c.id and uc.id.userId = :userId
			where c.id in :ids and c.active = true and (c.publicCommunity = true or uc.member = true)
			""")
	List<CommunityDTO> findViewableByIds(@Param("ids") List<Integer> ids, @Param("userId") Integer userId);

	@Query("""
			select new com.devclimb.community.CommunityDTO(c.id, c.name, c.imageUrl, c.bannerUrl, c.shoutout,
				c.publicCommunity, (select count(m) from UserCommunity m where m.id.communityId = c.id and m.member = true), true,
				uc.owner, c.createdAt, false, c.maxWarns)
			from Community c join UserCommunity uc on uc.id.communityId = c.id
			where uc.id.userId = :userId and uc.member = true and c.active = true
			order by uc.joinedAt desc
			""")
	List<CommunityDTO> findJoinedBy(@Param("userId") Integer userId);

	// Trang khám phá: id cộng đồng khớp bộ lọc, đã sắp xếp và cắt trang. Hiện cộng đồng công khai và cộng đồng riêng
	// tư mà người xem là thành viên. Lọc tag theo AND: số tag khớp phải bằng đúng số tag được yêu cầu.
	// :pattern luôn có giá trị ("%" khi không tìm) và :tagNames luôn có phần tử (chuỗi rỗng khi không lọc) vì
	// tham số NULL hay danh sách rỗng làm Postgres không suy được kiểu.
	@Query(nativeQuery = true, value = """
			SELECT c.comm_id FROM community c
			WHERE c.comm_isactive = true
				AND (c.comm_ispublic = true OR EXISTS (SELECT 1 FROM user_community m
					WHERE m.comm_id = c.comm_id AND m.user_id = :userId AND m.ucom_ismember = true))
				AND (LOWER(c.comm_name) LIKE :pattern OR LOWER(COALESCE(c.comm_shoutout, '')) LIKE :pattern)
				AND (SELECT COUNT(DISTINCT t.ctag_id) FROM ctag_community cc JOIN ctag t ON t.ctag_id = cc.ctag_id
					WHERE cc.comm_id = c.comm_id AND t.ctag_name IN (:tagNames)) = :tagCount
			ORDER BY
				(CASE WHEN :sort = 'members' THEN (SELECT COUNT(*) FROM user_community m2
					WHERE m2.comm_id = c.comm_id AND m2.ucom_ismember = true) END) DESC NULLS LAST,
				(CASE WHEN :sort = 'newest' THEN c.comm_createdat END) DESC NULLS LAST,
				LOWER(c.comm_name) ASC
			LIMIT :limit OFFSET :offset
			""")
	List<Integer> findExploreIds(@Param("userId") Integer userId, @Param("pattern") String pattern,
			@Param("tagNames") List<String> tagNames, @Param("tagCount") long tagCount, @Param("sort") String sort,
			@Param("limit") int limit, @Param("offset") int offset);

	@Query(nativeQuery = true, value = """
			SELECT COUNT(*) FROM community c
			WHERE c.comm_isactive = true
				AND (c.comm_ispublic = true OR EXISTS (SELECT 1 FROM user_community m
					WHERE m.comm_id = c.comm_id AND m.user_id = :userId AND m.ucom_ismember = true))
				AND (LOWER(c.comm_name) LIKE :pattern OR LOWER(COALESCE(c.comm_shoutout, '')) LIKE :pattern)
				AND (SELECT COUNT(DISTINCT t.ctag_id) FROM ctag_community cc JOIN ctag t ON t.ctag_id = cc.ctag_id
					WHERE cc.comm_id = c.comm_id AND t.ctag_name IN (:tagNames)) = :tagCount
			""")
	long countExplore(@Param("userId") Integer userId, @Param("pattern") String pattern,
			@Param("tagNames") List<String> tagNames, @Param("tagCount") long tagCount);

	// Các bảng dưới đây không có ON DELETE CASCADE tới community nên phải xóa tay, theo đúng thứ tự khóa ngoại.
	@Modifying(flushAutomatically = true, clearAutomatically = true)
	@Query(nativeQuery = true, value = "DELETE FROM appeal WHERE warn_id IN (SELECT warn_id FROM warn WHERE comm_id = :communityId)")
	void deleteAppealsOf(@Param("communityId") Integer communityId);

	@Modifying
	@Query(nativeQuery = true, value = "DELETE FROM warn WHERE comm_id = :communityId")
	void deleteWarningsOf(@Param("communityId") Integer communityId);

	@Modifying
	@Query(nativeQuery = true, value = "DELETE FROM cwarn WHERE comm_id = :communityId")
	void deleteCommunityWarningsOf(@Param("communityId") Integer communityId);

	@Modifying
	@Query(nativeQuery = true, value = "DELETE FROM submission WHERE puzz_id IN (SELECT puzz_id FROM puzzle WHERE comm_id = :communityId)")
	void deleteSubmissionsOf(@Param("communityId") Integer communityId);

	@Modifying
	@Query(nativeQuery = true, value = "DELETE FROM achievement WHERE cont_id IN (SELECT cont_id FROM contest WHERE comm_id = :communityId)")
	void deleteAchievementsOf(@Param("communityId") Integer communityId);

	@Modifying
	@Query(nativeQuery = true, value = "DELETE FROM contest WHERE comm_id = :communityId")
	void deleteContestsOf(@Param("communityId") Integer communityId);

	@Modifying
	@Query(nativeQuery = true, value = "DELETE FROM puzzle WHERE comm_id = :communityId")
	void deletePuzzlesOf(@Param("communityId") Integer communityId);

	@Modifying
	@Query(nativeQuery = true, value = "DELETE FROM community WHERE comm_id = :communityId")
	void deleteCommunityRow(@Param("communityId") Integer communityId);

	// Chuỗi ngày cho sparkline/chart; group theo ngày Việt Nam để khớp range của dashboard.
	@Query(value = """
			SELECT to_char((c.comm_createdat AT TIME ZONE 'Asia/Ho_Chi_Minh')::date, 'YYYY-MM-DD') AS day,
			       COUNT(*) AS cnt
			FROM community c
			WHERE c.comm_createdat >= (CAST(:fromDate AS date)::timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh')
			  AND c.comm_createdat < (CAST(:toDateExclusive AS date)::timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh')
			GROUP BY day
			ORDER BY day ASC
			""", nativeQuery = true)
	List<Object[]> countDailyCreatedBetween(
			@Param("fromDate") String fromDate,
			@Param("toDateExclusive") String toDateExclusive);

}
