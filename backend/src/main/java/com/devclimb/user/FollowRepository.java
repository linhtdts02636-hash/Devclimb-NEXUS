package com.devclimb.user;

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
	void followUser(@Param("followerId") Integer followerId, @Param("followeeId") Integer followeeId);

	void deleteByIdFollowerIdAndIdFolloweeId(Integer followerId, Integer followeeId);
}
