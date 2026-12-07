package com.devclimb.user;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Integer> {

	Optional<User> findByFirebaseUid(String firebaseUid);

	boolean existsByNameIgnoreCase(String name);

	// :pattern đã thoát bằng LikePattern, ký tự thoát là dấu gạch chéo ngược. Tên khớp đầu chuỗi xếp trước.
	@Query("SELECT u FROM User u WHERE u.active = true AND LOWER(u.name) LIKE :pattern ESCAPE '\\' "
			+ "ORDER BY CASE WHEN LOWER(u.name) LIKE :prefixPattern ESCAPE '\\' THEN 0 ELSE 1 END, LOWER(u.name)")
	List<User> searchActiveByName(@Param("pattern") String pattern, @Param("prefixPattern") String prefixPattern, Pageable pageable);
}
