package com.devclimb.report;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.devclimb.admin.AdminReportDTO;

public interface ReportRepository extends JpaRepository<Report, Integer> {

	// Khớp chỉ mục duy nhất uq_report_pending: coalesce lấy đúng cột đối tượng của loại đó.
	@Query("""
			select count(r) > 0 from Report r
			where r.reporterId = :reporterId and r.targetType = :targetType and r.status = :pending
				and coalesce(r.postId, r.communityId, r.targetUserId) = :targetId
			""")
	boolean existsPending(@Param("reporterId") Integer reporterId, @Param("targetType") ReportTargetType targetType,
			@Param("targetId") Integer targetId, @Param("pending") ReportStatus pending);

	// Khoá dòng khi đóng báo cáo, để hai quản trị viên xử lý cùng lúc không cùng thấy PENDING.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select r from Report r where r.id = :id")
	Optional<Report> findByIdForUpdate(@Param("id") Integer id);

	long countByStatus(ReportStatus status);

	// status và targetType nhận ALL hoặc đúng tên enum. Link bài viết trỏ tới bài gốc (qua tối đa 2 cấp comment/reply) khi đối tượng là comment.
	@Query(value = """
			select new com.devclimb.admin.AdminReportDTO(r.id, r.targetType, r.type, r.description, r.status, r.createdAt,
				r.targetLabel, r.communityId, r.targetUserId, reporter.name,
				(select coalesce(grand.id, par.id, p.id) from Post p left join p.parent par left join par.parent grand
					where p.id = r.postId),
				coalesce((select c.name from Community c where c.id = r.communityId),
					(select p.community.name from Post p where p.id = r.postId)),
				r.reviewedAt)
			from Report r join User reporter on reporter.id = r.reporterId
			where (:status = 'ALL' or cast(r.status as string) = :status)
				and (:targetType = 'ALL' or cast(r.targetType as string) = :targetType)
			order by r.createdAt desc, r.id desc
			""", countQuery = """
			select count(r) from Report r
			where (:status = 'ALL' or cast(r.status as string) = :status)
				and (:targetType = 'ALL' or cast(r.targetType as string) = :targetType)
			""")
	Page<AdminReportDTO> search(@Param("status") String status, @Param("targetType") String targetType,
			Pageable pageable);
}
