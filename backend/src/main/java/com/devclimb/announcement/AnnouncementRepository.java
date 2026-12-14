package com.devclimb.announcement;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AnnouncementRepository extends JpaRepository<Announcement, Integer> {

	// Trang lịch sử công khai: chỉ bản đã publish, ghim trước, sau đó mới nhất trước.
	// Ghim tối đa 5 nên toàn bộ ghim luôn nằm ở trang đầu.
	@Query("""
			select a from Announcement a
			join fetch a.author
			where a.published = true
			order by a.pinned desc, a.createdAt desc, a.id desc
			""")
	List<Announcement> findPage(Pageable pageable);

	// Trang quản lý của admin: giữ cả bản nháp để còn sửa/publish.
	@Query("""
			select a from Announcement a
			join fetch a.author
			order by a.pinned desc, a.createdAt desc, a.id desc
			""")
	List<Announcement> findManagePage(Pageable pageable);

	// Ribbon chỉ lấy các thông báo đã publish và còn hạn 7 ngày tính từ lần sửa gần nhất (hoặc lúc tạo).
	@Query("""
			select a from Announcement a
			join fetch a.author
			where a.published = true
			  and coalesce(a.updatedAt, a.createdAt) >= :cutoff
			order by coalesce(a.updatedAt, a.createdAt) desc, a.id desc
			""")
	List<Announcement> findRibbon(@Param("cutoff") Instant cutoff);

	// Tb "trước" khi xóa: cũ hơn liền kề theo thứ tự tạo mới nhất -> cũ nhất, không phụ thuộc ghim.
	@Query("""
			select a from Announcement a
			where a.createdAt < :createdAt
				or (a.createdAt = :createdAt and a.id < :id)
			order by a.createdAt desc, a.id desc
			""")
	List<Announcement> findOlder(@Param("createdAt") Instant createdAt, @Param("id") Integer id,
			Pageable pageable);

	long countByPinnedTrue();

	long countByPublishedTrue();

	long countByPinnedTrueAndPublishedTrue();
}
