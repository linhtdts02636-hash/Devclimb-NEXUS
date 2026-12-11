package com.devclimb.contest;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

// Repository truy vấn bảng contest
public interface ContestRepository extends JpaRepository<Contest, Integer> {

	List<Contest> findByCommunityId(Integer communityId);

	// Phân trang cuộc thi theo thời gian bắt đầu giảm dần (JOIN FETCH community là @ManyToOne nên JPA phân trang bằng SQL).
	@Query("SELECT c FROM Contest c LEFT JOIN FETCH c.community ORDER BY c.startTime DESC, c.id DESC")
	Slice<Contest> findPageOrdered(Pageable pageable);

	@Query("SELECT c FROM Contest c LEFT JOIN FETCH c.community WHERE c.community.id = :communityId ORDER BY c.startTime DESC, c.id DESC")
	Slice<Contest> findPageByCommunityIdOrdered(@Param("communityId") Integer communityId, Pageable pageable);

	// Tìm theo tiêu đề; :pattern đã được thoát bằng LikePattern với ký tự thoát là dấu gạch chéo ngược.
	@Query("SELECT c FROM Contest c LEFT JOIN FETCH c.community WHERE LOWER(c.title) LIKE :pattern ESCAPE '\\' ORDER BY c.startTime DESC, c.id DESC")
	Slice<Contest> findPageByTitleOrdered(@Param("pattern") String pattern, Pageable pageable);

	// Lấy chi tiết cuộc thi kèm dữ liệu cộng đồng
	@Query("SELECT c FROM Contest c LEFT JOIN FETCH c.community WHERE c.id = :id")
	Optional<Contest> findByIdWithCommunity(@Param("id") Integer id);

	// Lấy danh sách cuộc thi sắp diễn ra hoặc đang mở cho thanh bên trang Home.
	@Query("SELECT c FROM Contest c LEFT JOIN FETCH c.community WHERE c.endTime > :now ORDER BY c.startTime ASC, c.id ASC")
	List<Contest> findUpcomingContests(@Param("now") Instant now, Pageable pageable);
}
