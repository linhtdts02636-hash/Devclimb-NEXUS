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

import org.junit.jupiter.api.Tag;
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
@Tag("unit")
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
		// Hai dòng Owner và Member dùng chung; việc tạo hay sửa vai trò luôn tra tên của chúng để chặn trùng tên.
		lenient().when(roleRepository.findByNameIgnoreCase(RoleType.OWNER_ROLE_NAME))
				.thenReturn(Optional.of(role(1, RoleType.OWNER_ROLE_NAME, "#000000")));
		lenient().when(roleRepository.findByNameIgnoreCase(RoleType.DEFAULT_ROLE_NAME))
				.thenReturn(Optional.of(role(2, RoleType.DEFAULT_ROLE_NAME, "#888888")));
	}

	private void asCommunityOwner() {
		when(authenticationService.findCurrentUser(any())).thenReturn(user(OWNER_ID));
		when(userCommunityRepository.findById(new UserCommunityId(OWNER_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(membership(OWNER_ID, COMMUNITY_ID, true)));
		lenient().when(roleRepository.findCustomRolesOf(COMMUNITY_ID)).thenReturn(List.of());
		lenient().when(roleRepository.saveAndFlush(any(Role.class))).thenAnswer(inv -> {
			Role saved = inv.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 30);
			return saved;
		});
		lenient().when(roleRepository.save(any(Role.class))).thenAnswer(inv -> inv.getArgument(0));
	}

	private Role role(int id, String name, String color, CommunityPermission... permissions) {
		Set<CommunityPermission> set = permissions.length == 0
				? EnumSet.noneOf(CommunityPermission.class)
				: EnumSet.of(permissions[0], permissions);
		Role role = new Role(name, color, set);
		ReflectionTestUtils.setField(role, "id", id);
		return role;
	}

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

	@Test
	void updateDefaultRole_firstEditCreatesCommunityOwnRowAndLeavesSharedRowAlone() {
		asCommunityOwner();
		Role shared = role(2, RoleType.DEFAULT_ROLE_NAME, "#888888");
		when(roleRepository.findById(2)).thenReturn(Optional.of(shared));

		RoleDTO updated = roleService.updateRole(firebaseUser(), COMMUNITY_NAME, 2,
				new SaveRoleRequest("Student", "#4ad08a", List.of("CREATE_PUZZLES", "COMMENT")));

		assertThat(updated.id()).isEqualTo(30);
		assertThat(updated.name()).isEqualTo("Student");
		assertThat(updated.type()).isEqualTo(RoleType.DEFAULT);
		assertThat(updated.permissions()).containsExactlyInAnyOrder("CREATE_PUZZLES", "COMMENT");
		assertThat(publicCommunity.getDefaultRoleId()).isEqualTo(30);
		verify(communityRepository).save(publicCommunity);
		assertThat(shared.getName()).isEqualTo(RoleType.DEFAULT_ROLE_NAME);
		assertThat(shared.getPermissions()).isEmpty();
	}

	@Test
	void updateDefaultRole_danglingOwnRoleIdRecreatesTheRowInsteadOfEditingTheSharedOne() {
		asCommunityOwner();
		Role shared = role(2, RoleType.DEFAULT_ROLE_NAME, "#888888");
		publicCommunity.useDefaultRole(99);
		when(roleRepository.findById(2)).thenReturn(Optional.of(shared));
		when(roleRepository.findById(99)).thenReturn(Optional.empty());

		RoleDTO updated = roleService.updateRole(firebaseUser(), COMMUNITY_NAME, 2,
				new SaveRoleRequest("Student", "#4ad08a", List.of("COMMENT")));

		assertThat(updated.id()).isEqualTo(30);
		assertThat(publicCommunity.getDefaultRoleId()).isEqualTo(30);
		assertThat(shared.getName()).isEqualTo(RoleType.DEFAULT_ROLE_NAME);
		assertThat(shared.getPermissions()).isEmpty();
	}

	@Test
	void updateRole_roleNamedMemberThatBelongsToAnotherCommunityIsNotTreatedAsTheDefaultRole() {
		asCommunityOwner();
		when(roleRepository.findById(77)).thenReturn(Optional.of(role(77, RoleType.DEFAULT_ROLE_NAME, "#111111")));

		assertErrorCode(() -> roleService.updateRole(firebaseUser(), COMMUNITY_NAME, 77,
				new SaveRoleRequest("Hacked", "#123456", List.of())), ErrorCode.ROLE_NOT_FOUND);
		verify(roleRepository, never()).saveAndFlush(any(Role.class));
	}

	@Test
	void updateDefaultRole_laterEditsChangeTheCommunityOwnRowEvenWhenTheSharedIdIsSent() {
		asCommunityOwner();
		Role ownRow = role(30, "Student", "#4AD08A", CommunityPermission.COMMENT);
		publicCommunity.useDefaultRole(30);
		when(roleRepository.findById(2)).thenReturn(Optional.of(role(2, RoleType.DEFAULT_ROLE_NAME, "#888888")));
		when(roleRepository.findById(30)).thenReturn(Optional.of(ownRow));

		RoleDTO updated = roleService.updateRole(firebaseUser(), COMMUNITY_NAME, 2,
				new SaveRoleRequest("Learner", "#123456", List.of("RUN_CONTESTS")));

		assertThat(updated.id()).isEqualTo(30);
		assertThat(ownRow.getName()).isEqualTo("Learner");
		assertThat(ownRow.getPermissions()).containsExactly(CommunityPermission.RUN_CONTESTS);
		verify(roleRepository, never()).saveAndFlush(any(Role.class));
	}

	@Test
	void updateDefaultRole_canKeepTheNameMemberWhileChangingColorAndPermissions() {
		asCommunityOwner();
		when(roleRepository.findById(2)).thenReturn(Optional.of(role(2, RoleType.DEFAULT_ROLE_NAME, "#888888")));

		RoleDTO updated = roleService.updateRole(firebaseUser(), COMMUNITY_NAME, 2,
				new SaveRoleRequest("Member", "#6f93ff", List.of("ATTACH_FILES")));

		assertThat(updated.name()).isEqualTo("Member");
		assertThat(updated.color()).isEqualTo("#6F93FF");
	}

	@Test
	void updateDefaultRole_rejectsModerationPermissionsAndReservedOrTakenNames() {
		asCommunityOwner();
		when(roleRepository.findById(2)).thenReturn(Optional.of(role(2, RoleType.DEFAULT_ROLE_NAME, "#888888")));
		Role helper = role(15, "Helper", "#111111");
		when(roleRepository.findCustomRolesOf(COMMUNITY_ID)).thenReturn(List.of(helper));

		assertErrorCode(() -> roleService.updateRole(firebaseUser(), COMMUNITY_NAME, 2,
				new SaveRoleRequest("Member", "#111111", List.of("BAN_MEMBERS"))), ErrorCode.ROLE_PERMISSION_NOT_ALLOWED);
		assertErrorCode(() -> roleService.updateRole(firebaseUser(), COMMUNITY_NAME, 2,
				new SaveRoleRequest("Owner", "#111111", List.of())), ErrorCode.ROLE_NAME_INVALID);
		assertErrorCode(() -> roleService.updateRole(firebaseUser(), COMMUNITY_NAME, 2,
				new SaveRoleRequest("helper", "#111111", List.of())), ErrorCode.ROLE_NAME_TAKEN);
		verify(roleRepository, never()).saveAndFlush(any(Role.class));
	}

	@Test
	void updateOwnerRole_renamesAndRecolorsButIgnoresPermissions() {
		asCommunityOwner();
		when(roleRepository.findById(1)).thenReturn(Optional.of(role(1, RoleType.OWNER_ROLE_NAME, "#000000")));

		RoleDTO updated = roleService.updateRole(firebaseUser(), COMMUNITY_NAME, 1,
				new SaveRoleRequest("Chief", "#e7b44c", null));

		assertThat(updated.type()).isEqualTo(RoleType.OWNER);
		assertThat(updated.name()).isEqualTo("Chief");
		assertThat(updated.permissions()).hasSameSizeAs(CommunityPermission.values());
		assertThat(updated.memberCount()).isEqualTo(1L);
		assertThat(publicCommunity.getOwnerRoleId()).isEqualTo(30);
	}

	@Test
	void updateSystemRole_blocksTheNameOfTheOtherSystemRole() {
		asCommunityOwner();
		Role renamedOwner = role(31, "Chief", "#E7B44C");
		publicCommunity.useOwnerRole(31);
		when(roleRepository.findById(31)).thenReturn(Optional.of(renamedOwner));
		when(roleRepository.findById(2)).thenReturn(Optional.of(role(2, RoleType.DEFAULT_ROLE_NAME, "#888888")));

		assertErrorCode(() -> roleService.updateRole(firebaseUser(), COMMUNITY_NAME, 2,
				new SaveRoleRequest("chief", "#111111", List.of())), ErrorCode.ROLE_NAME_TAKEN);
	}

	@Test
	void updateSystemRole_isForTheCommunityOwnerOnly() {
		when(authenticationService.findCurrentUser(any())).thenReturn(user(ACTOR_ID));
		when(userCommunityRepository.findById(new UserCommunityId(ACTOR_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(membership(ACTOR_ID, COMMUNITY_ID, false)));

		assertErrorCode(() -> roleService.updateRole(firebaseUser(), COMMUNITY_NAME, 2,
				new SaveRoleRequest("Student", "#111111", List.of())), ErrorCode.COMMUNITY_FORBIDDEN);
	}

	@Test
	void customRoleCannotTakeTheRenamedOwnerName() {
		asCommunityOwner();
		publicCommunity.useOwnerRole(31);
		when(roleRepository.findById(31)).thenReturn(Optional.of(role(31, "Chief", "#E7B44C")));

		assertErrorCode(() -> roleService.createRole(firebaseUser(), COMMUNITY_NAME,
				new SaveRoleRequest("CHIEF", "#111111", List.of())), ErrorCode.ROLE_NAME_TAKEN);
	}

	@Test
	void ownRolesOfTheCommunity_areProtectedFromDeleteAndAssignAndShownInTheList() {
		asCommunityOwner();
		publicCommunity.useDefaultRole(30);
		publicCommunity.useOwnerRole(31);
		Role ownDefault = role(30, "Student", "#4AD08A", CommunityPermission.COMMENT);
		Role ownOwner = role(31, "Chief", "#E7B44C");
		when(roleRepository.findById(30)).thenReturn(Optional.of(ownDefault));
		when(roleRepository.findById(31)).thenReturn(Optional.of(ownOwner));
		when(userCommunityRepository.countByIdCommunityIdAndMemberTrue(COMMUNITY_ID)).thenReturn(42L);
		when(userCommunityRepository.findOwnerUserIdOf(COMMUNITY_ID)).thenReturn(Optional.of(OWNER_ID));
		when(userCommunityRoleRepository.findByIdCommunityId(COMMUNITY_ID)).thenReturn(List.of());

		assertErrorCode(() -> roleService.deleteRole(firebaseUser(), COMMUNITY_NAME, 30), ErrorCode.ROLE_PROTECTED);
		assertErrorCode(() -> roleService.deleteRole(firebaseUser(), COMMUNITY_NAME, 31), ErrorCode.ROLE_PROTECTED);

		List<RoleDTO> listed = roleService.listRoles(firebaseUser(), COMMUNITY_NAME);
		assertThat(listed).extracting(RoleDTO::name).containsExactly("Chief", "Student");
		assertThat(listed).extracting(RoleDTO::type).containsExactly(RoleType.OWNER, RoleType.DEFAULT);
		assertThat(listed).extracting(RoleDTO::memberCount).containsExactly(1L, 42L);
	}

	@Test
	void rolesByMemberAndDisplayRoles_showTheCommunityOwnNameInsteadOfTheSharedRow() {
		publicCommunity.useOwnerRole(31);
		publicCommunity.useDefaultRole(30);
		when(communityRepository.findById(COMMUNITY_ID)).thenReturn(Optional.of(publicCommunity));
		when(userCommunityRepository.findOwnerUserIdOf(COMMUNITY_ID)).thenReturn(Optional.of(OWNER_ID));
		when(userCommunityRoleRepository.findByIdCommunityId(COMMUNITY_ID)).thenReturn(List.of(
				new UserCommunityRole(OWNER_ID, COMMUNITY_ID, 1),
				new UserCommunityRole(TARGET_ID, COMMUNITY_ID, 2)));
		when(roleRepository.findAllById(any())).thenReturn(List.of(
				role(1, RoleType.OWNER_ROLE_NAME, "#000000"), role(2, RoleType.DEFAULT_ROLE_NAME, "#888888"),
				role(30, "Student", "#4AD08A"), role(31, "Chief", "#E7B44C")));

		Map<Integer, List<MemberRoleDTO>> byMember = roleService.rolesByMemberOf(COMMUNITY_ID);
		assertThat(byMember.get(OWNER_ID)).extracting(MemberRoleDTO::name).containsExactly("Chief");
		assertThat(byMember.get(OWNER_ID)).extracting(MemberRoleDTO::id).containsExactly(31);
		assertThat(byMember.get(TARGET_ID)).extracting(MemberRoleDTO::name).containsExactly("Student");
		assertThat(byMember.get(TARGET_ID)).extracting(MemberRoleDTO::type).containsExactly(RoleType.DEFAULT);

		Map<Integer, MemberRoleDTO> display = roleService.displayRolesByMemberOf(COMMUNITY_ID);
		assertThat(display.get(OWNER_ID).name()).isEqualTo("Chief");
		assertThat(display.get(OWNER_ID).type()).isEqualTo(RoleType.OWNER);
		assertThat(display).doesNotContainKey(TARGET_ID);
	}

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
