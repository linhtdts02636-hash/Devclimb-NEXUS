package com.devclimb.achievement;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AchievementRepository extends JpaRepository<Achievement, Integer> {

	Optional<Achievement> findFirstByContestIdOrderByIdAsc(Integer contestId);

	List<Achievement> findByContestIdInOrderByIdAsc(Collection<Integer> contestIds);

	// Lấy danh sách thành tích người dùng đã đạt được kèm nội dung và tên cuộc thi tương ứng.
	@Query(value = """
			SELECT
				a.achi_id AS id,
				a.achi_name AS name,
				a.achi_content AS content,
				c.cont_title AS contest,
				ua.uach_awardedat AS awardedAt,
				a.achi_image AS image
			FROM user_achievement ua
			JOIN achievement a ON a.achi_id = ua.achi_id
			JOIN contest c ON c.cont_id = a.cont_id
			WHERE ua.user_id = :userId
			ORDER BY ua.uach_awardedat DESC, a.achi_id DESC
			""", nativeQuery = true)
	List<UserAchievementView> findByUserId(@Param("userId") Integer userId);
}
