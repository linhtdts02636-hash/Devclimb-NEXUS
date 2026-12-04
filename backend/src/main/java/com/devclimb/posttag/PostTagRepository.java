package com.devclimb.posttag;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostTagRepository extends JpaRepository<PostTag, Integer> {

	List<PostTag> findByNameIn(Collection<String> names);

	// Upsert an toàn khi nhiều request tạo bài viết gắn cùng một tag đồng thời.
	@Modifying
	@Query(value = """
			INSERT INTO tag (tag_name)
			VALUES (:name)
			ON CONFLICT (tag_name) DO NOTHING
			""", nativeQuery = true)
	void insertIfAbsent(@Param("name") String name);
}
