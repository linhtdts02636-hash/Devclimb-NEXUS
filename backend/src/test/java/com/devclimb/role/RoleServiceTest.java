package com.devclimb.role;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.membership;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.user.User;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của vai trò dịch vụ bằng JUnit 5 và Mockito.
class RoleServiceTest {

	private static final int OWNER_ID = 1;
	private static final int ACTOR_ID = 2;
	private static final int TARGET_ID = 3;
	private static final int COMMUNITY_ID = 10;
	private static final String COMMUNITY_NAME = "algo";

	@Mock
	private RoleRepository roleRepository;
	@Mock
	private UserCommunityRoleRepository userCommunityRoleRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private CommunityAccessService communityAccessService;
	@Mock
	private AuthenticationService authenticationService;

	@InjectMocks
	private RoleService roleService;

	private Community publicCommunity;

	@BeforeEach
	void setUp() {
		publicCommunity = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		lenient().when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME))
				.thenReturn(Optional.of(publicCommunity));
	}

	private Role role(int id, String name, String color, CommunityPermission... permissions) {
		Set<CommunityPermission> set = permissions.length == 0
				? EnumSet.noneOf(CommunityPermission.class)
				: EnumSet.of(permissions[0], permissions);
		Role role = new Role(name, color, set);
		ReflectionTestUtils.setField(role, "id", id);
		return role;
	}

	// Tình huống: danh sách vai trò sorts chủ sở hữu rồi custom bằng quyền số lượng rồi thành viên và excludes chủ sở hữu marker. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listRoles_sortsOwnerThenCustomByPermissionCountThenMemberAndExcludesOwnerMarker() {
		when(authenticationService.findCurrentUser(any())).thenReturn(user(OWNER_ID));
		Role ownerRole = role(1, RoleType.OWNER_ROLE_NAME, "#000000");
		Role memberRole = role(2, RoleType.DEFAULT_ROLE_NAME, "#888888");
		Role smallRole = role(3, "Helper", "#111111", CommunityPermission.PIN_POSTS);
		Role bigRole = role(4, "Mod", "#222222", CommunityPermission.PIN_POSTS, CommunityPermission.REMOVE_CONTENT);

		when(roleRepository.findCustomRolesOf(COMMUNITY_ID)).thenReturn(List.of(smallRole, bigRole));
		when(roleRepository.findByNameIgnoreCase(RoleType.OWNER_ROLE_NAME)).thenReturn(Optional.of(ownerRole));
		when(roleRepository.findByNameIgnoreCase(RoleType.DEFAULT_ROLE_NAME)).thenReturn(Optional.of(memberRole));
		when(userCommunityRepository.findOwnerUserIdOf(COMMUNITY_ID)).thenReturn(Optional.of(OWNER_ID));
		when(userCommunityRoleRepository.findByIdCommunityId(COMMUNITY_ID)).thenReturn(List.of(
				new UserCommunityRole(OWNER_ID, COMMUNITY_ID, 4),
				new UserCommunityRole(TARGET_ID, COMMUNITY_ID, 4)));

		List<RoleDTO> result = roleService.listRoles(firebaseUser(), COMMUNITY_NAME);

		assertThat(result).extracting(RoleDTO::name).containsExactly("Owner", "Mod", "Helper", "Member");
		assertThat(result.get(1).memberCount()).isEqualTo(1L);
	}

	// Tình huống: vai trò bằng thành viên moderator ids và display vai trò aggregate correctly. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void rolesByMember_moderatorIds_andDisplayRoles_aggregateCorrectly() {
		Role ownerRole = role(1, RoleType.OWNER_ROLE_NAME, "#000000");
		Role memberRole = role(2, RoleType.DEFAULT_ROLE_NAME, "#888888");
		Role modRole = role(4, "Mod", "#222222", CommunityPermission.WARN_MEMBERS);

		when(userCommunityRepository.findOwnerUserIdOf(COMMUNITY_ID)).thenReturn(Optional.of(OWNER_ID));
		when(userCommunityRoleRepository.findByIdCommunityId(COMMUNITY_ID)).thenReturn(List.of(
				new UserCommunityRole(OWNER_ID, COMMUNITY_ID, 1),
				new UserCommunityRole(OWNER_ID, COMMUNITY_ID, 4),
				new UserCommunityRole(TARGET_ID, COMMUNITY_ID, 2),
				new UserCommunityRole(TARGET_ID, COMMUNITY_ID, 4)));
		when(roleRepository.findAllById(any())).thenReturn(List.of(ownerRole, memberRole, modRole));

		Map<Integer, List<MemberRoleDTO>> byMember = roleService.rolesByMemberOf(COMMUNITY_ID);
		assertThat(byMember.get(OWNER_ID)).extracting(MemberRoleDTO::name).containsExactly("Owner");
		assertThat(byMember.get(TARGET_ID)).extracting(MemberRoleDTO::name).containsExactly("Member", "Mod");

		Set<Integer> mods = roleService.moderatorUserIdsOf(COMMUNITY_ID);
		assertThat(mods).containsExactlyInAnyOrder(OWNER_ID, TARGET_ID);

		Map<Integer, MemberRoleDTO> display = roleService.displayRolesByMemberOf(COMMUNITY_ID);
		assertThat(display.get(OWNER_ID).name()).isEqualTo("Owner");
		assertThat(display.get(TARGET_ID).name()).isEqualTo("Mod");
	}

	// Tình huống: tạo vai trò xác thực input và lưu chủ sở hữu marker. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void createRole_validatesInputAndSavesOwnerMarker() {
		when(authenticationService.findCurrentUser(any())).thenReturn(user(OWNER_ID));
		when(userCommunityRepository.findById(new UserCommunityId(OWNER_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(membership(OWNER_ID, COMMUNITY_ID, true)));
		when(roleRepository.findCustomRolesOf(COMMUNITY_ID)).thenReturn(List.of());
		when(roleRepository.saveAndFlush(any(Role.class))).thenAnswer(inv -> {
			Role saved = inv.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 20);
			return saved;
		});

		RoleDTO created = roleService.createRole(firebaseUser(), COMMUNITY_NAME,
				new SaveRoleRequest("  Moderator  ", "#4ad08a", List.of("PIN_POSTS")));

		assertThat(created.id()).isEqualTo(20);
		assertThat(created.name()).isEqualTo("Moderator");
		assertThat(created.color()).isEqualTo("#4AD08A");
		verify(userCommunityRoleRepository).save(any(UserCommunityRole.class));
	}

	// Tình huống: tạo vai trò từ chối reserved tên trùng tên không hợp lệ color và không xác định quyền. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void createRole_rejectsReservedNameDuplicateNameInvalidColorAndUnknownPermission() {
		when(authenticationService.findCurrentUser(any())).thenReturn(user(OWNER_ID));
		when(userCommunityRepository.findById(new UserCommunityId(OWNER_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(membership(OWNER_ID, COMMUNITY_ID, true)));
		Role existing = role(15, "Helper", "#111111");
		when(roleRepository.findCustomRolesOf(COMMUNITY_ID)).thenReturn(List.of(existing));

		assertErrorCode(() -> roleService.createRole(firebaseUser(), COMMUNITY_NAME,
				new SaveRoleRequest("Owner", "#111111", List.of())), ErrorCode.ROLE_NAME_INVALID);

		assertErrorCode(() -> roleService.createRole(firebaseUser(), COMMUNITY_NAME,
				new SaveRoleRequest("helper", "#111111", List.of())), ErrorCode.ROLE_NAME_TAKEN);

		assertErrorCode(() -> roleService.createRole(firebaseUser(), COMMUNITY_NAME,
				new SaveRoleRequest("Reviewer", "red", List.of())), ErrorCode.ROLE_COLOR_INVALID);

		assertErrorCode(() -> roleService.createRole(firebaseUser(), COMMUNITY_NAME,
				new SaveRoleRequest("Reviewer", "#111111", List.of("FLY"))), ErrorCode.PERMISSION_UNKNOWN);
	}

	// Tình huống: cập nhật và xoá vai trò enforce chủ sở hữu và custom vai trò kiểm tra. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void updateAndDeleteRole_enforceOwnerAndCustomRoleChecks() {
		when(authenticationService.findCurrentUser(any())).thenReturn(user(OWNER_ID));
		when(userCommunityRepository.findById(new UserCommunityId(OWNER_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(membership(OWNER_ID, COMMUNITY_ID, true)));

		Role ownerRole = role(1, RoleType.OWNER_ROLE_NAME, "#000000");
		when(roleRepository.findById(1)).thenReturn(Optional.of(ownerRole));
		assertErrorCode(() -> roleService.deleteRole(firebaseUser(), COMMUNITY_NAME, 1), ErrorCode.ROLE_PROTECTED);

		Role custom = role(20, "Helper", "#111111", CommunityPermission.PIN_POSTS);
		when(roleRepository.findById(20)).thenReturn(Optional.of(custom));
		when(roleRepository.findCustomRolesOf(COMMUNITY_ID)).thenReturn(List.of(custom));
		when(userCommunityRoleRepository.findByIdCommunityId(COMMUNITY_ID)).thenReturn(List.of());
		when(roleRepository.save(custom)).thenReturn(custom);

		RoleDTO updated = roleService.updateRole(firebaseUser(), COMMUNITY_NAME, 20,
				new SaveRoleRequest("Curator", "#123456", List.of("PIN_POSTS")));
		assertThat(updated.name()).isEqualTo("Curator");

		roleService.deleteRole(firebaseUser(), COMMUNITY_NAME, 20);
		verify(roleRepository).delete(custom);
	}

	// Tình huống: assign unassign và xoá thành viên enforce hierarchy và protection. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void assignUnassignAndRemoveMember_enforceHierarchyAndProtection() {
		User actor = user(ACTOR_ID);
		when(authenticationService.findCurrentUser(any())).thenReturn(actor);
		when(communityAccessService.permissionsOf(ACTOR_ID, COMMUNITY_ID))
				.thenReturn(EnumSet.of(CommunityPermission.MANAGE_MEMBERS, CommunityPermission.PIN_POSTS));

		UserCommunity targetMembership = membership(TARGET_ID, COMMUNITY_ID, false);
		when(userCommunityRepository.findById(new UserCommunityId(TARGET_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(targetMembership));

		Role pinRole = role(20, "Pinner", "#111111", CommunityPermission.PIN_POSTS);
		Role banRole = role(21, "Banner", "#111111", CommunityPermission.BAN_MEMBERS);
		when(roleRepository.findCustomRolesOf(COMMUNITY_ID)).thenReturn(List.of(pinRole, banRole));
		when(roleRepository.findById(20)).thenReturn(Optional.of(pinRole));
		when(roleRepository.findById(21)).thenReturn(Optional.of(banRole));

		// Không thể gán vai trò chứa quyền mà mình không có.
		assertErrorCode(() -> roleService.assignRole(firebaseUser(), COMMUNITY_NAME, TARGET_ID, 21),
				ErrorCode.PERMISSION_DENIED);

		roleService.assignRole(firebaseUser(), COMMUNITY_NAME, TARGET_ID, 20);
		verify(userCommunityRoleRepository).save(any(UserCommunityRole.class));

		roleService.unassignRole(firebaseUser(), COMMUNITY_NAME, TARGET_ID, 20);
		verify(userCommunityRoleRepository).deleteById(new UserCommunityRoleId(TARGET_ID, COMMUNITY_ID, 20));

		// Không thể tự kick chính mình.
		assertErrorCode(() -> roleService.removeMember(firebaseUser(), COMMUNITY_NAME, ACTOR_ID),
				ErrorCode.MEMBER_PROTECTED);

		when(communityAccessService.permissionsOf(TARGET_ID, COMMUNITY_ID))
				.thenReturn(EnumSet.of(CommunityPermission.PIN_POSTS));
		roleService.removeMember(firebaseUser(), COMMUNITY_NAME, TARGET_ID);
		assertThat(targetMembership.isMember()).isFalse();
		verify(userCommunityRoleRepository).deleteByIdUserIdAndIdCommunityId(TARGET_ID, COMMUNITY_ID);
		verify(roleRepository, never()).delete(any());
	}
}
