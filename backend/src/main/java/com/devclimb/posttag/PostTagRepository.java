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

	// Đếm số bài viết đang dùng từng tag (tối đa 10 tag khớp từ khóa, sắp xếp giảm dần theo số lượt dùng).
	@Query(value = """
			SELECT t.tag_id, t.tag_name, COUNT(pt.post_id)
			FROM tag t
			LEFT JOIN post_tag pt ON pt.tag_id = t.tag_id
			WHERE LOWER(t.tag_name) LIKE :pattern ESCAPE '\\'
			GROUP BY t.tag_id, t.tag_name
			ORDER BY COUNT(pt.post_id) DESC, t.tag_name ASC
			LIMIT 10
			""", nativeQuery = true)
	List<Object[]> findTagUsage(@Param("pattern") String pattern);
}
