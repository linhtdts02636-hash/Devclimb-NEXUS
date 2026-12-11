package com.devclimb.achievement;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AchievementRepository extends JpaRepository<Achievement, Integer> {

	Optional<Achievement> findFirstByContestIdOrderByIdAsc(Integer contestId);

	List<Achievement> findByContestIdInOrderByIdAsc(Collection<Integer> contestIds);

	// Xóa toàn bộ thành tích gắn với cuộc thi trước khi xóa cuộc thi (tránh lỗi RESTRICT).
	@Modifying
	@Query(value = "DELETE FROM achievement WHERE cont_id = :contestId", nativeQuery = true)
	void deleteByContestId(@Param("contestId") Integer contestId);

	// Kiểm tra người dùng đã đạt thành tích này hay chưa.
	@Query(value = """
			SELECT EXISTS(
				SELECT 1
				FROM user_achievement
				WHERE user_id = :userId AND achi_id = :achievementId
			)
			""", nativeQuery = true)
	boolean existsUserAchievement(@Param("userId") Integer userId, @Param("achievementId") Integer achievementId);

	// Trao thành tích cho người dùng nếu chưa có (idempotent).
	@Modifying
	@Query(value = """
			INSERT INTO user_achievement (user_id, achi_id)
			VALUES (:userId, :achievementId)
			ON CONFLICT (user_id, achi_id) DO NOTHING
			""", nativeQuery = true)
	void awardToUser(@Param("userId") Integer userId, @Param("achievementId") Integer achievementId);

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
