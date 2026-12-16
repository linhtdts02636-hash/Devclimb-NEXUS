package com.devclimb.role;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoleRepository extends JpaRepository<Role, Integer> {

	// Chỉ gọi với các tên dành riêng. Vai trò riêng của một cộng đồng cũng có thể mang tên Owner hay Member (đổi màu hoặc
	// quyền mà giữ tên), nên lấy dòng có id nhỏ nhất, tức dòng dùng chung được tạo từ đầu.
	@Query("select r from Role r where lower(r.name) = lower(:name) order by r.id limit 1")
	Optional<Role> findByNameIgnoreCase(@Param("name") String name);

	// Vai trò tuỳ chỉnh thuộc về cộng đồng thông qua dòng user_community_role của chủ cộng đồng, tạo cùng lúc với vai trò.
	@Query("""
			select r from Role r
			where lower(r.name) not in ('owner', 'member')
				and r.id in (select ucr.id.roleId from UserCommunityRole ucr where ucr.id.communityId = :communityId)
			order by lower(r.name)
			""")
	List<Role> findCustomRolesOf(@Param("communityId") Integer communityId);

	// Quyền từ các vai trò được gán cộng với quyền của vai trò mặc định riêng của cộng đồng (nếu có).
	// Vai trò mặc định áp cho mọi thành viên kể cả người không có dòng gán nào, nên gộp vào một truy vấn để đỡ một lượt gọi DB.
	@Query("""
			select p from Role r join r.permissions p
			where r.id in (select ucr.id.roleId from UserCommunityRole ucr
				where ucr.id.userId = :userId and ucr.id.communityId = :communityId)
				or r.id = (select c.defaultRoleId from Community c where c.id = :communityId)
			""")
	List<CommunityPermission> findPermissionsHeldBy(@Param("userId") Integer userId,
			@Param("communityId") Integer communityId);

	// Các dòng permission và user_community_role bị xoá theo vai trò nhờ ON DELETE CASCADE.
	// Ngoài vai trò tuỳ chỉnh còn xoá hai vai trò Member và Owner riêng của cộng đồng; dòng dùng chung không bao giờ được trỏ tới từ cột này.
	@Modifying
	@Query(nativeQuery = true, value = """
			DELETE FROM role
			WHERE (lower(role_name) NOT IN ('owner', 'member')
					AND role_id IN (SELECT role_id FROM user_community_role WHERE comm_id = :communityId))
				OR role_id IN (SELECT comm_defaultroleid FROM community WHERE comm_id = :communityId)
				OR role_id IN (SELECT comm_ownerroleid FROM community WHERE comm_id = :communityId)
			""")
	void deleteCustomRolesOf(@Param("communityId") Integer communityId);
}
