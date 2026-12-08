package com.devclimb.posttag;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostTagLinkRepository extends JpaRepository<PostTagLink, PostTagLinkId> {

	@Query("""
			SELECT ptl.post.id, ptl.tag.name
			FROM PostTagLink ptl
			WHERE ptl.post.id IN :postIds
			ORDER BY ptl.post.id ASC, ptl.tag.name ASC
			""")
	List<Object[]> findTagNamesByPostIds(@Param("postIds") List<Integer> postIds);
}
