package com.devclimb.upload;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AttachmentRepository extends JpaRepository<Attachment, Integer> {

	// Một truy vấn cho cả trang bài viết, tránh truy vấn từng bài.
	List<Attachment> findByPostIdInOrderByIdAsc(Collection<Integer> postIds);

	@Query("select a.url from Attachment a where a.postId = :postId")
	List<String> findUrlsByPostId(@Param("postId") Integer postId);

	@Query("select a.url from Attachment a where a.postId in (select p.id from Post p where p.community.id = :communityId)")
	List<String> findUrlsByCommunityId(@Param("communityId") Integer communityId);

	@Query("""
			select a.url from Attachment a
			where a.postId in (select p.id from Post p where p.author.id = :userId and p.community.id = :communityId)
			""")
	List<String> findUrlsByAuthorInCommunity(@Param("userId") Integer userId, @Param("communityId") Integer communityId);
}
