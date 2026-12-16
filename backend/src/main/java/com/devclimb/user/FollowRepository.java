package com.devclimb.user;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FollowRepository extends JpaRepository<Follow, FollowId> {

	long countByIdFollowerId(Integer followerId);

	long countByIdFolloweeId(Integer followeeId);

	boolean existsByIdFollowerIdAndIdFolloweeId(Integer followerId, Integer followeeId);

	// Thêm quan hệ theo dõi (idempotent nếu đã theo dõi từ trước).
	@Modifying
	@Query(value = """
			INSERT INTO follow (foll_followerid, foll_followeeid)
			VALUES (:followerId, :followeeId)
			ON CONFLICT (foll_followerid, foll_followeeid) DO NOTHING
			""", nativeQuery = true)
	int followUser(@Param("followerId") Integer followerId, @Param("followeeId") Integer followeeId);

	// Bảng follow không có cột thời gian nên không sắp theo ngày theo dõi được; sắp theo tên để danh sách ổn định.
	@Query("""
			SELECT new com.devclimb.user.UserSearchResultDTO(u.id, u.name, u.imageUrl)
			FROM Follow f, User u
			WHERE f.id.followerId = :followerId AND u.id = f.id.followeeId AND u.active = true
			ORDER BY LOWER(u.name), u.id
			""")
	List<UserSearchResultDTO> findFollowedUsers(@Param("followerId") Integer followerId, Pageable pageable);

	void deleteByIdFollowerIdAndIdFolloweeId(Integer followerId, Integer followeeId);
}
