package com.devclimb.post;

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
			order by p.id desc
			""")
	List<PostDTO> findUserPosts(@Param("userId") Integer userId, @Param("beforeId") Integer beforeId,
			Pageable pageable);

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
