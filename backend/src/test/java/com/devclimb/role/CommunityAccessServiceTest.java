package com.devclimb.role;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.membership;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
class CommunityAccessServiceTest {

	private static final int COMMUNITY_ID = 10;
	private static final int ACTOR_ID = 1;
	private static final int TARGET_ID = 2;

	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private RoleRepository roleRepository;
	@InjectMocks
	private CommunityAccessService communityAccessService;

	private void givenMembership(UserCommunity membership) {
		when(userCommunityRepository.findById(membership.getId())).thenReturn(Optional.of(membership));
	}

	private void givenRolePermissions(int userId, CommunityPermission... permissions) {
		when(roleRepository.findPermissionsHeldBy(userId, COMMUNITY_ID)).thenReturn(List.of(permissions));
	}

	@Test
	void ownerHasEveryPermissionIncludingModerationOnes() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, true));

		Set<CommunityPermission> permissions = communityAccessService.permissionsOf(ACTOR_ID, COMMUNITY_ID);

		assertThat(permissions).isEqualTo(EnumSet.allOf(CommunityPermission.class));
		assertThat(permissions).contains(CommunityPermission.WARN_MEMBERS, CommunityPermission.BAN_MEMBERS,
				CommunityPermission.ATTACH_FILES);
	}

	@Test
	void personWithoutMembershipRowHasNoPermissions() {
		when(userCommunityRepository.findById(new UserCommunityId(ACTOR_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		assertThat(communityAccessService.permissionsOf(ACTOR_ID, COMMUNITY_ID)).isEmpty();
	}

	@Test
	void memberWhoLeftHasNoPermissionsAndRolesAreNotEvenLoaded() {
		UserCommunity membership = membership(ACTOR_ID, COMMUNITY_ID, false);
		membership.leave();
		givenMembership(membership);

		assertThat(communityAccessService.permissionsOf(ACTOR_ID, COMMUNITY_ID)).isEmpty();
		verifyNoInteractions(roleRepository);
	}

	@Test
	void bannedMemberHasNoPermissions() {
		UserCommunity membership = membership(ACTOR_ID, COMMUNITY_ID, false);
		membership.ban();
		givenMembership(membership);

		assertThat(communityAccessService.permissionsOf(ACTOR_ID, COMMUNITY_ID)).isEmpty();
		verifyNoInteractions(roleRepository);
	}

	@Test
	void memberGetsTheUnionOfTheirRolePermissions() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenRolePermissions(ACTOR_ID, CommunityPermission.ATTACH_FILES, CommunityPermission.WARN_MEMBERS,
				CommunityPermission.ATTACH_FILES);

		assertThat(communityAccessService.permissionsOf(ACTOR_ID, COMMUNITY_ID))
				.containsExactlyInAnyOrder(CommunityPermission.ATTACH_FILES, CommunityPermission.WARN_MEMBERS);
	}

	@Test
	void requirePermissionRejectsMemberWithoutIt() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenRolePermissions(ACTOR_ID, CommunityPermission.PIN_POSTS);

		assertErrorCode(
				() -> communityAccessService.requirePermission(ACTOR_ID, COMMUNITY_ID, CommunityPermission.ATTACH_FILES),
				ErrorCode.PERMISSION_DENIED);
	}

	@Test
	void requireModerationOverReturnsTheTargetWhenActorOutranksThem() {
		UserCommunity target = membership(TARGET_ID, COMMUNITY_ID, false);
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenMembership(target);
		givenRolePermissions(ACTOR_ID, CommunityPermission.WARN_MEMBERS, CommunityPermission.PIN_POSTS);
		givenRolePermissions(TARGET_ID, CommunityPermission.PIN_POSTS);

		UserCommunity result = communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.WARN_MEMBERS);

		assertThat(result).isSameAs(target);
	}

	@Test
	void requireModerationOverRejectsActorWithoutTheRequiredPermission() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenRolePermissions(ACTOR_ID, CommunityPermission.PIN_POSTS);

		assertErrorCode(() -> communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.BAN_MEMBERS), ErrorCode.PERMISSION_DENIED);
	}

	@Test
	void requireModerationOverRejectsSelfTarget() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenRolePermissions(ACTOR_ID, CommunityPermission.WARN_MEMBERS);

		assertErrorCode(() -> communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, ACTOR_ID,
				CommunityPermission.WARN_MEMBERS), ErrorCode.MEMBER_PROTECTED);
	}

	@Test
	void requireModerationOverRejectsTheOwner() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenMembership(membership(TARGET_ID, COMMUNITY_ID, true));
		givenRolePermissions(ACTOR_ID, CommunityPermission.BAN_MEMBERS);

		assertErrorCode(() -> communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.BAN_MEMBERS), ErrorCode.MEMBER_PROTECTED);
	}

	@Test
	void requireModerationOverRejectsUnknownTarget() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenRolePermissions(ACTOR_ID, CommunityPermission.WARN_MEMBERS);
		when(userCommunityRepository.findById(new UserCommunityId(TARGET_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		assertErrorCode(() -> communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.WARN_MEMBERS), ErrorCode.MEMBER_NOT_FOUND);
	}

	@Test
	void requireModerationOverRejectsTargetWithPermissionsTheActorLacks() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenMembership(membership(TARGET_ID, COMMUNITY_ID, false));
		givenRolePermissions(ACTOR_ID, CommunityPermission.WARN_MEMBERS);
		givenRolePermissions(TARGET_ID, CommunityPermission.BAN_MEMBERS);

		assertErrorCode(() -> communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.WARN_MEMBERS), ErrorCode.PERMISSION_DENIED);
	}
}
