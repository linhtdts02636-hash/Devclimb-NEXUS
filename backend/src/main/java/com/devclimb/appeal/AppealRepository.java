package com.devclimb.appeal;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.devclimb.admin.AdminAppealDTO;

public interface AppealRepository extends JpaRepository<Appeal, Integer> {

	// Khoá dòng khi duyệt, để hai quản trị viên duyệt cùng lúc không cùng thấy PENDING.
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select a from Appeal a where a.id = :id")
	Optional<Appeal> findByIdForUpdate(@Param("id") Integer id);

	boolean existsByWarnId(Integer warnId);

	long countByStatus(AppealStatus status);

	List<Appeal> findByWarnIdIn(Collection<Integer> warnIds);

	// status nhận ALL hoặc đúng tên enum. banned: tài khoản (hoặc cộng đồng) của cảnh cáo đang bị khoá.
	@Query(value = """
			select new com.devclimb.admin.AdminAppealDTO(a.id, a.status, a.content, a.createdAt, a.reviewedAt,
				u.id, u.name, w.id, w.type, w.reason, w.startDate, w.communityId, c.name,
				(case when w.communityId is null then (case when u.active = false then true else false end)
					else (case when c.active = false then true else false end) end))
			from Appeal a join User u on u.id = a.userId join SystemWarn w on w.id = a.warnId
				left join Community c on c.id = w.communityId
			where (:status = 'ALL' or cast(a.status as string) = :status)
			order by a.createdAt desc, a.id desc
			""", countQuery = """
			select count(a) from Appeal a
			where (:status = 'ALL' or cast(a.status as string) = :status)
			""")
	Page<AdminAppealDTO> search(@Param("status") String status, Pageable pageable);
}
