package com.devclimb.post;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostRepository extends JpaRepository<Post, Integer> {

	// Phân trang theo id giảm dần: id tăng theo thời gian tạo nên thứ tự này trùng với "mới nhất trước",
	// và con trỏ chỉ cần là id bài cuối cùng đã tải.
	@Query("""
			select new com.devclimb.post.PostDTO(p.id, p.community.id, p.author.id, p.author.name, p.author.imageUrl,
				p.title, p.content, p.createdAt, p.updatedAt, p.pinned)
			from Post p
			where p.community.id = :communityId and p.parent is null and p.pinned = false and p.id < :beforeId
			order by p.id desc
			""")
	List<PostDTO> findFeedPage(@Param("communityId") Integer communityId, @Param("beforeId") Integer beforeId,
			Pageable pageable);

	@Query("""
			select new com.devclimb.post.PostDTO(p.id, p.community.id, p.author.id, p.author.name, p.author.imageUrl,
				p.title, p.content, p.createdAt, p.updatedAt, p.pinned)
			from Post p
			where p.community.id = :communityId and p.parent is null and p.pinned = true
			order by p.id desc
			""")
	List<PostDTO> findPinned(@Param("communityId") Integer communityId);

	// Xoá hết bài và bình luận của một người trong một cộng đồng; bình luận con, file đính kèm và reaction bị xoá theo bằng ON DELETE CASCADE.
	// Bài thảo luận puzzle có comm_id null nên không bị ảnh hưởng.
	@Modifying
	@Query("delete from Post p where p.author.id = :userId and p.community.id = :communityId")
	int deleteByAuthorInCommunity(@Param("userId") Integer userId, @Param("communityId") Integer communityId);

	// Phân trang cuộn vô hạn cho thảo luận puzzle theo con trỏ beforeId giảm dần.
	@Query("""
			select new com.devclimb.post.PostDTO(p.id, c.id, p.author.id, p.author.name, p.author.imageUrl,
				p.title, p.content, p.createdAt, p.updatedAt, p.pinned)
			from Post p
			left join p.community c
			where p.puzzle.id = :puzzleId and p.parent is null and p.id < :beforeId
			order by p.id desc
			""")
	List<PostDTO> findPuzzleDiscussions(@Param("puzzleId") Integer puzzleId, @Param("beforeId") Integer beforeId,
			Pageable pageable);

	// Phân trang cuộn vô hạn cho bài viết của một người dùng trên trang hồ sơ.
	@Query("""
			select new com.devclimb.post.PostDTO(p.id, c.id, p.author.id, p.author.name, p.author.imageUrl,
				p.title, p.content, p.createdAt, p.updatedAt, p.pinned)
			from Post p
			left join p.community c
			where p.author.id = :userId and p.parent is null and p.id < :beforeId
				and (c is null or c.active = true)
			order by p.id desc
			""")
	List<PostDTO> findUserPosts(@Param("userId") Integer userId, @Param("beforeId") Integer beforeId,
			Pageable pageable);

	// Chỉ bài top-level trong community; comment (parent != null) và thảo luận puzzle (community = null) không tính.
	@Query("select count(p) from Post p where p.community is not null and p.parent is null")
	long countCommunityPosts();

	// newInRange dùng cùng điều kiện top-level community post nhưng giới hạn theo thời gian tạo.
	@Query("""
			select count(p) from Post p
			where p.community is not null and p.parent is null
			  and p.createdAt >= :from and p.createdAt < :to
			""")
	long countCommunityPostsCreatedBetween(@Param("from") Instant from, @Param("to") Instant to);

	// Chuỗi ngày cho sparkline/chart; giữ đúng điều kiện top-level community post như count phía trên.
	@Query(value = """
			SELECT to_char((p.post_createdat AT TIME ZONE 'Asia/Ho_Chi_Minh')::date, 'YYYY-MM-DD') AS day,
			       COUNT(*) AS cnt
			FROM post p
			WHERE p.post_createdat >= (CAST(:fromDate AS date)::timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh')
			  AND p.post_createdat < (CAST(:toDateExclusive AS date)::timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh')
			  AND p.comm_id IS NOT NULL
			  AND p.post_parentid IS NULL
			GROUP BY day
			ORDER BY day ASC
			""", nativeQuery = true)
	List<Object[]> countDailyCommunityPostsCreatedBetween(
			@Param("fromDate") String fromDate,
			@Param("toDateExclusive") String toDateExclusive);

	// Nạp hàng loạt bài viết công khai/cộng đồng theo danh sách id đã xếp hạng cho Home feed.
	@Query("""
			select new com.devclimb.post.PostDTO(p.id, c.id, p.author.id, p.author.name, p.author.imageUrl,
				p.title, p.content, p.createdAt, p.updatedAt, p.pinned)
			from Post p
			left join p.community c
			where p.id in :ids and p.parent is null
			""")
	List<PostDTO> findFeedPostsByIds(@Param("ids") List<Integer> ids);

	// Đếm số bài thảo luận/bình luận gắn với từng puzzle để tính điểm đề xuất.
	@Query("""
			select p.puzzle.id, count(p)
			from Post p
			where p.puzzle.id in :puzzleIds
			group by p.puzzle.id
			""")
	List<Object[]> countPuzzlePostsByPuzzleIds(@Param("puzzleIds") List<Integer> puzzleIds);

	// Lấy số lượng bài thảo luận lớn nhất trên một puzzle toàn hệ thống để chuẩn hóa logNorm.
	@Query(value = """
			SELECT COALESCE(MAX(cnt), 1)
			FROM (
				SELECT COUNT(*) AS cnt
				FROM post
				WHERE puzz_id IS NOT NULL
				GROUP BY puzz_id
			) sub
			""", nativeQuery = true)
	long findMaxPuzzlePostCount();
}
