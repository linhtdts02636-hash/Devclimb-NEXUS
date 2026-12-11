package com.devclimb.moderation;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.membership;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.BannedMemberDTO;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.post.PostRepository;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.role.RoleService;
import com.devclimb.upload.AttachmentCleanupService;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
class BanServiceTest {

	private static final int ACTOR_ID = 1;
	private static final int TARGET_ID = 2;
	private static final int COMMUNITY_ID = 10;
	private static final String COMMUNITY_NAME = "algorithms";

	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private CommunityAccessService communityAccessService;
	@Mock
	private RoleService roleService;
	@Mock
	private PostRepository postRepository;
	@Mock
	private AttachmentCleanupService attachmentCleanupService;
	@Mock
	private com.devclimb.notification.NotificationPublisher notificationPublisher;
	@InjectMocks
	private BanService banService;

	@BeforeEach
	void givenSignedInActorAndExistingCommunity() {
		// lenient vì test banMember gọi thẳng, không đi qua bước tra người dùng và cộng đồng.
		lenient().when(authenticationService.findCurrentUser(any())).thenReturn(user(ACTOR_ID));
		lenient().when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME))
				.thenReturn(Optional.of(community(COMMUNITY_ID, COMMUNITY_NAME, true, 3)));
	}

	@Test
	void banMarksMemberAsBannedAndRemovesTheirRoles() {
		UserCommunity target = membership(TARGET_ID, COMMUNITY_ID, false);
		when(communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.BAN_MEMBERS)).thenReturn(target);

		banService.ban(firebaseUser(), COMMUNITY_NAME, TARGET_ID);

		assertThat(target.isBanned()).isTrue();
		assertThat(target.isMember()).isFalse();
		verify(userCommunityRepository).save(target);
		verify(roleService).clearRolesOf(TARGET_ID, COMMUNITY_ID);
		InOrder order = inOrder(attachmentCleanupService, postRepository);
		order.verify(attachmentCleanupService).removeFilesOfAuthorInCommunity(TARGET_ID, COMMUNITY_ID);
		order.verify(postRepository).deleteByAuthorInCommunity(TARGET_ID, COMMUNITY_ID);
	}

	@Test
	void banWithoutPermissionOrAgainstProtectedTargetChangesNothing() {
		when(communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.BAN_MEMBERS)).thenThrow(new ApiException(ErrorCode.MEMBER_PROTECTED));

		assertErrorCode(() -> banService.ban(firebaseUser(), COMMUNITY_NAME, TARGET_ID), ErrorCode.MEMBER_PROTECTED);
		verify(userCommunityRepository, never()).save(any());
		verify(roleService, never()).clearRolesOf(any(), any());
		verify(postRepository, never()).deleteByAuthorInCommunity(any(), any());
		verify(attachmentCleanupService, never()).removeFilesOfAuthorInCommunity(any(), any());
	}

	@Test
	void banMemberUsedByAutomaticBanSetsFlagsAndClearsRoles() {
		UserCommunity target = membership(TARGET_ID, COMMUNITY_ID, false);

		banService.banMember(target);

		assertThat(target.isBanned()).isTrue();
		assertThat(target.isMember()).isFalse();
		verify(userCommunityRepository).save(target);
		verify(roleService).clearRolesOf(TARGET_ID, COMMUNITY_ID);
		verify(postRepository).deleteByAuthorInCommunity(TARGET_ID, COMMUNITY_ID);
	}

	@Test
	void unbanClearsTheBanButDoesNotRestoreMembership() {
		UserCommunity target = membership(TARGET_ID, COMMUNITY_ID, false);
		target.ban();
		when(userCommunityRepository.findById(new UserCommunityId(TARGET_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(target));

		banService.unban(firebaseUser(), COMMUNITY_NAME, TARGET_ID);

		verify(communityAccessService).requirePermission(ACTOR_ID, COMMUNITY_ID, CommunityPermission.BAN_MEMBERS);
		assertThat(target.isBanned()).isFalse();
		assertThat(target.isMember()).isFalse();
		verify(userCommunityRepository).save(target);
	}

	@Test
	void unbanOfSomeoneWhoIsNotBannedIsRejected() {
		UserCommunity target = membership(TARGET_ID, COMMUNITY_ID, false);
		when(userCommunityRepository.findById(new UserCommunityId(TARGET_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(target));

		assertErrorCode(() -> banService.unban(firebaseUser(), COMMUNITY_NAME, TARGET_ID), ErrorCode.MEMBER_NOT_BANNED);
		verify(userCommunityRepository, never()).save(any());
	}

	@Test
	void unbanOfUnknownUserIsRejected() {
		when(userCommunityRepository.findById(new UserCommunityId(TARGET_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		assertErrorCode(() -> banService.unban(firebaseUser(), COMMUNITY_NAME, TARGET_ID), ErrorCode.MEMBER_NOT_BANNED);
	}

	@Test
	void unbanWithoutPermissionIsRejected() {
		doThrow(new ApiException(ErrorCode.PERMISSION_DENIED)).when(communityAccessService)
				.requirePermission(ACTOR_ID, COMMUNITY_ID, CommunityPermission.BAN_MEMBERS);

		assertErrorCode(() -> banService.unban(firebaseUser(), COMMUNITY_NAME, TARGET_ID), ErrorCode.PERMISSION_DENIED);
		verify(userCommunityRepository, never()).save(any());
	}

	@Test
	void bannedListNeedsBanPermission() {
		List<BannedMemberDTO> banned = List.of(new BannedMemberDTO(TARGET_ID, "user2", null));
		when(userCommunityRepository.findBannedMembersOf(COMMUNITY_ID)).thenReturn(banned);

		List<BannedMemberDTO> result = banService.listBanned(firebaseUser(), COMMUNITY_NAME);

		verify(communityAccessService).requirePermission(ACTOR_ID, COMMUNITY_ID, CommunityPermission.BAN_MEMBERS);
		assertThat(result).isEqualTo(banned);
	}

	@Test
	void bannedListWithoutPermissionIsRejected() {
		doThrow(new ApiException(ErrorCode.PERMISSION_DENIED)).when(communityAccessService)
				.requirePermission(ACTOR_ID, COMMUNITY_ID, CommunityPermission.BAN_MEMBERS);

		assertErrorCode(() -> banService.listBanned(firebaseUser(), COMMUNITY_NAME), ErrorCode.PERMISSION_DENIED);
		verify(userCommunityRepository, never()).findBannedMembersOf(any());
	}
}
