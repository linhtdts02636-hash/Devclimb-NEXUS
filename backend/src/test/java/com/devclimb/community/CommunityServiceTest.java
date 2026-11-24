package com.devclimb.community;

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

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.config.R2Properties;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.RoleService;

@ExtendWith(MockitoExtension.class)
class CommunityServiceTest {

	private static final int USER_ID = 5;
	private static final int COMMUNITY_ID = 10;
	private static final String COMMUNITY_NAME = "algorithms";

	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private RoleService roleService;
	@Mock
	private CommunityAccessService communityAccessService;

	private CommunityService communityService;
	private Community publicCommunity;

	@BeforeEach
	void setUp() {
		R2Properties r2Properties = new R2Properties("account", "key", "secret", "bucket", "https://cdn.example.com");
		communityService = new CommunityService(communityRepository, userCommunityRepository, authenticationService,
				r2Properties, roleService, communityAccessService);
		publicCommunity = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		when(authenticationService.findCurrentUser(any())).thenReturn(user(USER_ID));
		// lenient vì test cộng đồng riêng tư tra một tên khác.
		lenient().when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME)).thenReturn(Optional.of(publicCommunity));
	}

	private void givenMembership(UserCommunity membership) {
		when(userCommunityRepository.findById(new UserCommunityId(USER_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(membership));
	}

	@Test
	void bannedUserCannotJoinAgain() {
		UserCommunity banned = membership(USER_ID, COMMUNITY_ID, false);
		banned.ban();
		givenMembership(banned);

		assertErrorCode(() -> communityService.join(firebaseUser(), COMMUNITY_NAME), ErrorCode.USER_BANNED);
		verify(userCommunityRepository, never()).save(any());
		verify(roleService, never()).assignDefaultRole(any(), any());
	}

	@Test
	void bannedUserCannotSeeOrJoinAPrivateCommunity() {
		Community privateCommunity = community(COMMUNITY_ID, "secret", false, 3);
		when(communityRepository.findByNameAndActiveTrue("secret")).thenReturn(Optional.of(privateCommunity));
		UserCommunity banned = membership(USER_ID, COMMUNITY_ID, false);
		banned.ban();
		givenMembership(banned);

		assertErrorCode(() -> communityService.join(firebaseUser(), "secret"), ErrorCode.COMMUNITY_NOT_FOUND);
	}

	@Test
	void currentMemberCannotJoinTwice() {
		givenMembership(membership(USER_ID, COMMUNITY_ID, false));

		assertErrorCode(() -> communityService.join(firebaseUser(), COMMUNITY_NAME), ErrorCode.ALREADY_MEMBER);
		verify(userCommunityRepository, never()).save(any());
	}

	@Test
	void personWhoLeftEarlierJoinsAgainOnTheSameRow() {
		UserCommunity former = membership(USER_ID, COMMUNITY_ID, false);
		former.leave();
		givenMembership(former);

		communityService.join(firebaseUser(), COMMUNITY_NAME);

		assertThat(former.isMember()).isTrue();
		assertThat(former.isBanned()).isFalse();
		verify(userCommunityRepository).save(former);
		verify(roleService).assignDefaultRole(USER_ID, COMMUNITY_ID);
	}

	@Test
	void firstTimeJoinCreatesAMemberRowWithTheDefaultRole() {
		when(userCommunityRepository.findById(new UserCommunityId(USER_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		communityService.join(firebaseUser(), COMMUNITY_NAME);

		ArgumentCaptor<UserCommunity> saved = ArgumentCaptor.forClass(UserCommunity.class);
		verify(userCommunityRepository).save(saved.capture());
		assertThat(saved.getValue().isMember()).isTrue();
		assertThat(saved.getValue().isOwner()).isFalse();
		verify(roleService).assignDefaultRole(USER_ID, COMMUNITY_ID);
	}

	@Test
	void leavingKeepsTheRowButClearsMembershipAndRoles() {
		UserCommunity member = membership(USER_ID, COMMUNITY_ID, false);
		givenMembership(member);

		communityService.leave(firebaseUser(), COMMUNITY_NAME);

		assertThat(member.isMember()).isFalse();
		assertThat(member.isBanned()).isFalse();
		verify(userCommunityRepository).save(member);
		verify(userCommunityRepository, never()).delete(any());
		verify(roleService).clearRolesOf(USER_ID, COMMUNITY_ID);
	}

	@Test
	void ownerCannotLeave() {
		givenMembership(membership(USER_ID, COMMUNITY_ID, true));

		assertErrorCode(() -> communityService.leave(firebaseUser(), COMMUNITY_NAME), ErrorCode.OWNER_CANNOT_LEAVE);
		verify(roleService, never()).clearRolesOf(any(), any());
	}

	@Test
	void personWhoAlreadyLeftCannotLeaveAgain() {
		UserCommunity former = membership(USER_ID, COMMUNITY_ID, false);
		former.leave();
		givenMembership(former);

		assertErrorCode(() -> communityService.leave(firebaseUser(), COMMUNITY_NAME), ErrorCode.NOT_A_MEMBER);
	}

	@Test
	void nonOwnerCannotUpdateTheCommunity() {
		givenMembership(membership(USER_ID, COMMUNITY_ID, false));
		UpdateCommunityRequest request = new UpdateCommunityRequest(null, "About", true, null, null);

		assertErrorCode(() -> communityService.update(firebaseUser(), COMMUNITY_NAME, request),
				ErrorCode.COMMUNITY_FORBIDDEN);
	}

	@Test
	void formerOwnerRowThatIsNotAMemberCannotUpdate() {
		UserCommunity former = membership(USER_ID, COMMUNITY_ID, false);
		former.leave();
		givenMembership(former);
		UpdateCommunityRequest request = new UpdateCommunityRequest(null, "About", true, null, null);

		assertErrorCode(() -> communityService.update(firebaseUser(), COMMUNITY_NAME, request),
				ErrorCode.COMMUNITY_FORBIDDEN);
	}
}
