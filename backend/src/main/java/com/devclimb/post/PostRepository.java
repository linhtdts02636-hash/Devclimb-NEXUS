package com.devclimb.post;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PostRepository extends JpaRepository<Post, Integer> {

	// Phan trang theo id giam dan: id tang theo thoi gian tao nen thuc te nay tuong ung voi "moi nhat truoc",
	// va con tro chi can la id bai cuoi cung da tai.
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

	// Xoa het bai va binh luan cua mot nguoi trong mot cong dong; binh luan con, file dinh kem va reaction bi xoa theo ON DELETE CASCADE.
	// Bai thao luan puzzle co comm_id null nen khong bi anh huong.
	@Modifying
	@Query("delete from Post p where p.author.id = :userId and p.community.id = :communityId")
	int deleteByAuthorInCommunity(@Param("userId") Integer userId, @Param("communityId") Integer communityId);

	// Phan trang cuon vo han cho thao luan puzzle theo con tro beforeId giam dan.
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

	// Phan trang cuon vo han cho bai viet cua mot nguoi dung tren trang ho so.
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

	// Chi bai top-level trong community; comment (parent != null) va thao luan puzzle (community = null) khong tinh.
	@Query("select count(p) from Post p where p.community is not null and p.parent is null")
	long countCommunityPosts();

	// newInRange dung cung dieu kien top-level community post nhung gioi han theo thoi gian tao.
	@Query("""
			select count(p) from Post p
			where p.community is not null and p.parent is null
			  and p.createdAt >= :from and p.createdAt < :to
			""")
	long countCommunityPostsCreatedBetween(@Param("from") Instant from, @Param("to") Instant to);

	// Chuoi ngay cho sparkline/chart; giu dung dieu kien top-level community post nhu count phia tren.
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

	// Nap hang loat bai viet cong khai/cong dong theo danh sach id de xep hang cho Home feed.
	@Query("""
			select new com.devclimb.post.PostDTO(p.id, c.id, p.author.id, p.author.name, p.author.imageUrl,
				p.title, p.content, p.createdAt, p.updatedAt, p.pinned)
			from Post p
			left join p.community c
			where p.id in :ids and p.parent is null
			""")
	List<PostDTO> findFeedPostsByIds(@Param("ids") List<Integer> ids);

	// Dem so bai thao luan/binh luan gan voi tung puzzle de tinh diem de xuat.
	@Query("""
			select p.puzzle.id, count(p)
			from Post p
			where p.puzzle.id in :puzzleIds and p.parent is null
			group by p.puzzle.id
			""")
	List<Object[]> countPuzzlePostsByPuzzleIds(@Param("puzzleIds") List<Integer> puzzleIds);

	// Lay so luong bai thao luan lon nhat tren mot puzzle toan he thong de chuan hoa logNorm.
	@Query(value = """
			SELECT COALESCE(MAX(cnt), 1)
			FROM (
				SELECT COUNT(*) AS cnt
				FROM post
				WHERE puzz_id IS NOT NULL AND post_parentid IS NULL
				GROUP BY puzz_id
			) sub
			""", nativeQuery = true)
	long findMaxPuzzlePostCount();

	// Dem tong so comment + reply cua tung post goc cong dong (bao gom moi cap trong cay comment).
	// Dung batch de gan commentCount vao PostDTO ma khong gay N+1.
	@Query(value = """
			WITH RECURSIVE comment_tree AS (
				SELECT c.post_id AS comment_id, c.post_parentid AS root_post_id
				FROM post c
				JOIN post root ON root.post_id = c.post_parentid
				WHERE c.post_parentid IN (:postIds)
				  AND root.post_parentid IS NULL
				UNION ALL
				SELECT child.post_id AS comment_id, tree.root_post_id
				FROM post child
				JOIN comment_tree tree ON child.post_parentid = tree.comment_id
			)
			SELECT root_post_id, COUNT(*) AS comment_count
			FROM comment_tree
			GROUP BY root_post_id
			""", nativeQuery = true)
	List<Object[]> countCommentsByRootPostIds(@Param("postIds") List<Integer> postIds);

	// Lay comment cap 1 cua post goc cong dong (moi -> cu), cursor theo id giam dan.
	// Service da kiem tra root post hop le truoc khi goi query nay.
	@Query("""
			select p.id, p.parent.id,
				p.author.id, p.author.name, p.author.imageUrl,
				p.content, p.createdAt, p.updatedAt,
				parent.author.id, parent.author.name
			from Post p
			join p.parent parent
			where p.parent.id = :postId
			  and p.id < :beforeId
			order by p.id desc
			""")
	List<Object[]> findTopLevelCommentRows(@Param("postId") Integer postId, @Param("beforeId") Integer beforeId,
			Pageable pageable);

	// Lay toan bo reply trong thread cua 1 comment goc (flattened, cu -> moi).
	// Dung cho UI 2 lop: lop 1 la comment goc, lop 2 la tat ca reply con/chau trong nhanh do.
	@Query(value = """
			WITH RECURSIVE subtree AS (
				SELECT p.post_id, p.post_parentid, p.comm_id
				FROM post p
				WHERE p.post_id = :rootCommentId
				  AND p.post_parentid IS NOT NULL
				UNION ALL
				SELECT child.post_id, child.post_parentid, child.comm_id
				FROM post child
				JOIN subtree s ON child.post_parentid = s.post_id
			)
			SELECT p.post_id, p.post_parentid,
			       u.user_id, u.user_name, u.user_image,
			       p.post_content, p.post_createdat, p.post_updatedat,
			       pa.user_id AS reply_to_user_id, pa.user_name AS reply_to_name
			FROM post p
			JOIN subtree s ON s.post_id = p.post_id
			JOIN users u ON u.user_id = p.user_id
			JOIN post parent ON parent.post_id = p.post_parentid
			JOIN users pa ON pa.user_id = parent.user_id
			WHERE p.post_id <> :rootCommentId
			  AND (:afterId IS NULL OR p.post_id > :afterId)
			ORDER BY p.post_id ASC
			""", nativeQuery = true)
	List<Object[]> findThreadReplyRows(@Param("rootCommentId") Integer rootCommentId,
			@Param("afterId") Integer afterId, Pageable pageable);

	// Dem tong so reply (moi cap con/chau) trong thread cua tung comment goc.
	@Query(value = """
			WITH RECURSIVE subtree AS (
				SELECT p.post_id, p.post_parentid, p.comm_id, p.post_id AS root_id
				FROM post p
				WHERE p.post_id IN (:rootCommentIds)
				  AND p.post_parentid IS NOT NULL
				UNION ALL
				SELECT child.post_id, child.post_parentid, child.comm_id, s.root_id
				FROM post child
				JOIN subtree s ON child.post_parentid = s.post_id
			)
			SELECT root_id, COUNT(*)
			FROM subtree
			WHERE post_id <> root_id
			GROUP BY root_id
			""", nativeQuery = true)
	List<Object[]> countThreadRepliesByRootCommentIds(@Param("rootCommentIds") List<Integer> rootCommentIds);

	// Tim bai goc cong dong theo tu khoa (tieu de hoac noi dung da bo the HTML) va tag. Chi lay bai cua cong dong dang
	// hoat dong ma nguoi xem doc duoc. Moi nhom tag (:tagGroup1..5) la "co it nhat mot trong cac tag"; cac nhom noi voi
	// nhau bang AND. Nhom khong dung duoc truyen la danh sach chi co chuoi rong, ten tag that khong bao gio rong nen
	// dieu kien '' IN (...) bo qua nhom do.
	// :pattern luon co gia tri ("%" khi khong tim) vi tham so NULL lam Postgres khong suy duoc kieu.
	@Query(nativeQuery = true, value = """
			SELECT p.post_id FROM post p
			JOIN community c ON c.comm_id = p.comm_id
			WHERE p.post_parentid IS NULL AND p.puzz_id IS NULL AND p.post_id < :beforeId
				AND c.comm_isactive = true
				AND (c.comm_ispublic = true OR EXISTS (SELECT 1 FROM user_community m
					WHERE m.comm_id = c.comm_id AND m.user_id = :userId AND m.ucom_ismember = true))
				AND (:pattern = '%'
					OR LOWER(COALESCE(p.post_title, '')) LIKE :pattern ESCAPE '\\'
					OR LOWER(regexp_replace(replace(p.post_content, '&nbsp;', ' '), '<[^>]*>', '', 'g')) LIKE :pattern ESCAPE '\\')
				AND ('' IN (:tagGroup1) OR EXISTS (SELECT 1 FROM post_tag pt JOIN tag t ON t.tag_id = pt.tag_id
					WHERE pt.post_id = p.post_id AND t.tag_name IN (:tagGroup1)))
				AND ('' IN (:tagGroup2) OR EXISTS (SELECT 1 FROM post_tag pt JOIN tag t ON t.tag_id = pt.tag_id
					WHERE pt.post_id = p.post_id AND t.tag_name IN (:tagGroup2)))
				AND ('' IN (:tagGroup3) OR EXISTS (SELECT 1 FROM post_tag pt JOIN tag t ON t.tag_id = pt.tag_id
					WHERE pt.post_id = p.post_id AND t.tag_name IN (:tagGroup3)))
				AND ('' IN (:tagGroup4) OR EXISTS (SELECT 1 FROM post_tag pt JOIN tag t ON t.tag_id = pt.tag_id
					WHERE pt.post_id = p.post_id AND t.tag_name IN (:tagGroup4)))
				AND ('' IN (:tagGroup5) OR EXISTS (SELECT 1 FROM post_tag pt JOIN tag t ON t.tag_id = pt.tag_id
					WHERE pt.post_id = p.post_id AND t.tag_name IN (:tagGroup5)))
			ORDER BY p.post_id DESC
			LIMIT :limit
			""")
	List<Integer> searchCommunityPostIds(@Param("userId") Integer userId, @Param("pattern") String pattern,
			@Param("tagGroup1") List<String> tagGroup1, @Param("tagGroup2") List<String> tagGroup2,
			@Param("tagGroup3") List<String> tagGroup3, @Param("tagGroup4") List<String> tagGroup4,
			@Param("tagGroup5") List<String> tagGroup5, @Param("beforeId") int beforeId, @Param("limit") int limit);

	// Lay toan bo id trong subtree cua mot comment (bao gom chinh comment do) de xoa cascade.
	// Chi lay node co parent != null de tranh xoa nham post goc.
	@Query(value = """
			WITH RECURSIVE subtree AS (
				SELECT p.post_id, p.post_parentid, p.comm_id
				FROM post p
				WHERE p.post_id = :commentId
				  AND p.post_parentid IS NOT NULL
				UNION ALL
				SELECT child.post_id, child.post_parentid, child.comm_id
				FROM post child
				JOIN subtree s ON child.post_parentid = s.post_id
			)
			SELECT post_id FROM subtree
			""", nativeQuery = true)
	List<Integer> findCommentSubtreeIds(@Param("commentId") Integer commentId);
}
