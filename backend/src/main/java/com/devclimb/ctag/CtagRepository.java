package com.devclimb.ctag;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CtagRepository extends JpaRepository<Ctag, Integer> {

	List<Ctag> findByNameIn(Collection<String> names);

	// Hai request tạo tag cùng lúc có thể cùng tạo một tag. Upsert giúp tránh
	// lỗi unique constraint trên ctag_name.
	@Modifying
	@Query(value = """
			INSERT INTO ctag (ctag_name)
			VALUES (:name)
			ON CONFLICT (ctag_name) DO NOTHING
			""", nativeQuery = true)
	void insertIfAbsent(@Param("name") String name);

	// Đếm số community đang dùng từng tag bằng một query aggregate duy nhất.
	// LEFT JOIN để tag chưa gắn community nào vẫn xuất hiện với count = 0.
	@Query(value = """
			SELECT c.ctag_id, c.ctag_name, COUNT(cc.comm_id)
			FROM ctag c
			LEFT JOIN ctag_community cc ON cc.ctag_id = c.ctag_id
			WHERE c.ctag_name LIKE :pattern
			GROUP BY c.ctag_id, c.ctag_name
			ORDER BY COUNT(cc.comm_id) DESC, c.ctag_name ASC
			""", nativeQuery = true)
	List<Object[]> findTagUsage(@Param("pattern") String pattern);
}
