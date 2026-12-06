package com.devclimb.user;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Integer> {

	Optional<User> findByFirebaseUid(String firebaseUid);

	boolean existsByNameIgnoreCase(String name);

	// Đếm user tạo trong khoảng [from, to) đã được service quy đổi sang Instant.
	@Query("select count(u) from User u where u.createdAt >= :from and u.createdAt < :to")
	long countCreatedBetween(@Param("from") Instant from, @Param("to") Instant to);

	// Active + Locked luôn bằng tổng user vì user_isactive chỉ có true/false.
	@Query("select count(u) from User u where u.active = true")
	long countActive();

	@Query("select count(u) from User u where u.active = false")
	long countLocked();

	// Chuỗi ngày cho sparkline/chart; group theo ngày Việt Nam để khớp range của dashboard.
	@Query(value = """
			SELECT to_char((u.user_createdat AT TIME ZONE 'Asia/Ho_Chi_Minh')::date, 'YYYY-MM-DD') AS day,
			       COUNT(*) AS cnt
			FROM users u
			WHERE u.user_createdat >= (CAST(:fromDate AS date)::timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh')
			  AND u.user_createdat < (CAST(:toDateExclusive AS date)::timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh')
			GROUP BY day
			ORDER BY day ASC
			""", nativeQuery = true)
	List<Object[]> countDailyCreatedBetween(
			@Param("fromDate") String fromDate,
			@Param("toDateExclusive") String toDateExclusive);

}
