package com.devclimb.admin;

import java.time.Instant;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.devclimb.user.User;

// Danh sách cho trang quản trị. status nhận all, active hoặc banned; pattern đã là dạng %từ khoá% viết thường.
public interface AdminListRepository extends JpaRepository<User, Integer> {

	@Query(value = """
			select new com.devclimb.admin.AdminUserDTO(u.id, u.name, u.email, u.imageUrl, u.admin, u.active, u.createdAt,
				(select count(w) from SystemWarn w where w.warneeId = u.id and w.communityId is null
					and w.active = true and w.endDate > :now))
			from User u
			where (lower(u.name) like :pattern escape '\\' or lower(u.email) like :pattern escape '\\')
				and (:status = 'all' or (:status = 'active' and u.active = true) or (:status = 'banned' and u.active = false))
			order by u.createdAt desc, u.id desc
			""", countQuery = """
			select count(u) from User u
			where (lower(u.name) like :pattern escape '\\' or lower(u.email) like :pattern escape '\\')
				and (:status = 'all' or (:status = 'active' and u.active = true) or (:status = 'banned' and u.active = false))
			""")
	Page<AdminUserDTO> searchUsers(@Param("pattern") String pattern, @Param("status") String status,
			@Param("now") Instant now, Pageable pageable);

	@Query(value = """
			select new com.devclimb.admin.AdminCommunityDTO(c.id, c.name, c.imageUrl, c.publicCommunity, c.active, c.createdAt,
				(select count(m) from UserCommunity m where m.id.communityId = c.id and m.member = true),
				(select max(o.name) from UserCommunity uc join User o on o.id = uc.id.userId
					where uc.id.communityId = c.id and uc.owner = true),
				(select count(w) from SystemWarn w where w.communityId = c.id and w.active = true and w.endDate > :now))
			from Community c
			where lower(c.name) like :pattern escape '\\'
				and (:status = 'all' or (:status = 'active' and c.active = true) or (:status = 'banned' and c.active = false))
			order by c.createdAt desc, c.id desc
			""", countQuery = """
			select count(c) from Community c
			where lower(c.name) like :pattern escape '\\'
				and (:status = 'all' or (:status = 'active' and c.active = true) or (:status = 'banned' and c.active = false))
			""")
	Page<AdminCommunityDTO> searchCommunities(@Param("pattern") String pattern, @Param("status") String status,
			@Param("now") Instant now, Pageable pageable);
}
