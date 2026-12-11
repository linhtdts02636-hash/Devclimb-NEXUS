package com.devclimb.community;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.membership;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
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
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.admin.SystemWarnRepository;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.config.R2Properties;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.ctag.CtagService;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.RoleService;
import com.devclimb.upload.AttachmentCleanupService;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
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
	@Mock
	private AttachmentCleanupService attachmentCleanupService;
	@Mock
	private CtagService ctagService;

	@Mock
	private SystemWarnRepository systemWarnRepository;

	private CommunityService communityService;
	private Community publicCommunity;

	@BeforeEach
	void setUp() {
		R2Properties r2Properties = new R2Properties("account", "key", "secret", "bucket", "https://cdn.example.com");
		communityService = new CommunityService(communityRepository, userCommunityRepository, authenticationService,
				r2Properties, roleService, communityAccessService, attachmentCleanupService, ctagService, systemWarnRepository);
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
		UpdateCommunityRequest request = new UpdateCommunityRequest(null, "About", true, null, null, null);

		assertErrorCode(() -> communityService.update(firebaseUser(), COMMUNITY_NAME, request),
				ErrorCode.COMMUNITY_FORBIDDEN);
	}

	@Test
	void formerOwnerRowThatIsNotAMemberCannotUpdate() {
		UserCommunity former = membership(USER_ID, COMMUNITY_ID, false);
		former.leave();
		givenMembership(former);
		UpdateCommunityRequest request = new UpdateCommunityRequest(null, "About", true, null, null, null);

		assertErrorCode(() -> communityService.update(firebaseUser(), COMMUNITY_NAME, request),
				ErrorCode.COMMUNITY_FORBIDDEN);
	}

	@Test
	void create_normalizesNameAndAssignsOwnerRole() {
		when(communityRepository.existsByName("algo-club")).thenReturn(false);
		when(communityRepository.saveAndFlush(any(Community.class))).thenAnswer(inv -> {
			Community saved = inv.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 99);
			return saved;
		});

		CommunityDTO created = communityService.create(firebaseUser(),
				new CreateCommunityRequest("  Algo-Club  ", "  Learn together  ", true,
						"https://cdn.example.com/communities/5/icon.png", null, null));

		assertThat(created.name()).isEqualTo("algo-club");
		assertThat(created.shoutout()).isEqualTo("Learn together");
		assertThat(created.membership().isOwner()).isTrue();
		verify(roleService).assignOwnerRole(USER_ID, 99);
	}

	@Test
	void create_rejectsInvalidNameDuplicateNameLongShoutoutAndExternalImage() {
		assertErrorCode(() -> communityService.create(firebaseUser(),
				new CreateCommunityRequest("-bad-", null, true, null, null, null)), ErrorCode.COMMUNITY_NAME_INVALID);

		when(communityRepository.existsByName("taken")).thenReturn(true);
		assertErrorCode(() -> communityService.create(firebaseUser(),
				new CreateCommunityRequest("taken", null, true, null, null, null)), ErrorCode.COMMUNITY_NAME_TAKEN);

		when(communityRepository.existsByName("valid-name")).thenReturn(false);
		assertErrorCode(() -> communityService.create(firebaseUser(),
				new CreateCommunityRequest("valid-name", "a".repeat(301), true, null, null, null)),
				ErrorCode.COMMUNITY_SHOUTOUT_TOO_LONG);

		assertErrorCode(() -> communityService.create(firebaseUser(),
				new CreateCommunityRequest("valid-name", null, true, "https://evil.example.com/a.png", null, null)),
				ErrorCode.IMAGE_URL_INVALID);
	}

	@Test
	void get_hidesPrivateCommunityFromNonMembers() {
		CommunityDTO privateView = CommunityDTO.of(community(20, "secret", false, 3), 1, false, false);
		when(communityRepository.findViewableByName("secret", USER_ID)).thenReturn(Optional.of(privateView));

		assertErrorCode(() -> communityService.get(firebaseUser(), "secret"), ErrorCode.COMMUNITY_NOT_FOUND);
	}

	@Test
	void get_tellsMembersOfAFrozenCommunityWhyItIsGone() {
		Community frozen = community(30, "frozen", false, 3);
		frozen.ban();
		when(communityRepository.findViewableByName("frozen", USER_ID)).thenReturn(Optional.empty());
		when(communityRepository.findByName("frozen")).thenReturn(Optional.of(frozen));
		when(userCommunityRepository.findById(new UserCommunityId(USER_ID, 30)))
				.thenReturn(Optional.of(membership(USER_ID, 30, false)));
		when(systemWarnRepository.latestActiveReasonOfCommunity(30)).thenReturn(Optional.of("Illegal content"));

		assertThatThrownBy(() -> communityService.get(firebaseUser(), "frozen"))
				.isInstanceOfSatisfying(ApiException.class, exception -> {
					assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.COMMUNITY_BANNED);
					assertThat(exception.getMessage()).endsWith("Reason: Illegal content");
				});
	}

	@Test
	void get_tellsOutsidersAPublicCommunityIsFrozen() {
		Community frozen = community(30, "frozen", true, 3);
		frozen.ban();
		when(communityRepository.findViewableByName("frozen", USER_ID)).thenReturn(Optional.empty());
		when(communityRepository.findByName("frozen")).thenReturn(Optional.of(frozen));

		assertErrorCode(() -> communityService.get(firebaseUser(), "frozen"), ErrorCode.COMMUNITY_BANNED);
	}

	@Test
	void get_hidesAFrozenPrivateCommunityFromOutsiders() {
		Community frozen = community(30, "frozen", false, 3);
		frozen.ban();
		when(communityRepository.findViewableByName("frozen", USER_ID)).thenReturn(Optional.empty());
		when(communityRepository.findByName("frozen")).thenReturn(Optional.of(frozen));
		when(userCommunityRepository.findById(new UserCommunityId(USER_ID, 30))).thenReturn(Optional.empty());

		assertErrorCode(() -> communityService.get(firebaseUser(), "frozen"), ErrorCode.COMMUNITY_NOT_FOUND);
	}

	@Test
	void listByIds_returnsEmptyForEmptyListAndRejectsOverLimit() {
		assertThat(communityService.listByIds(firebaseUser(), List.of())).isEmpty();

		List<Integer> tooMany = java.util.stream.IntStream.rangeClosed(1, 21).boxed().toList();
		assertErrorCode(() -> communityService.listByIds(firebaseUser(), tooMany), ErrorCode.TOO_MANY_IDS);
	}

	@Test
	void update_allowsOwnerToRenameAndUpdateFields() {
		givenMembership(membership(USER_ID, COMMUNITY_ID, true));
		when(communityRepository.existsByName("new-algo")).thenReturn(false);
		when(userCommunityRepository.countByIdCommunityIdAndMemberTrue(COMMUNITY_ID)).thenReturn(4L);

		CommunityDTO updated = communityService.update(firebaseUser(), COMMUNITY_NAME,
				new UpdateCommunityRequest("new-algo", "Updated", false, null, null, null));

		assertThat(updated.name()).isEqualTo("new-algo");
		assertThat(updated.shoutout()).isEqualTo("Updated");
		assertThat(updated.isPublic()).isFalse();
		assertThat(updated.memberCount()).isEqualTo(4);
	}

	@Test
	void delete_requiresOwnerAndExactConfirmationBeforeCascading() {
		givenMembership(membership(USER_ID, COMMUNITY_ID, false));
		assertErrorCode(() -> communityService.delete(firebaseUser(), COMMUNITY_NAME,
				new DeleteCommunityRequest(COMMUNITY_NAME)), ErrorCode.COMMUNITY_FORBIDDEN);

		givenMembership(membership(USER_ID, COMMUNITY_ID, true));
		assertErrorCode(() -> communityService.delete(firebaseUser(), COMMUNITY_NAME,
				new DeleteCommunityRequest("wrong")), ErrorCode.DELETE_CONFIRMATION_MISMATCH);

		communityService.delete(firebaseUser(), COMMUNITY_NAME, new DeleteCommunityRequest(COMMUNITY_NAME));
		verify(attachmentCleanupService).removeFilesOfCommunity(COMMUNITY_ID);
		verify(roleService).deleteCustomRolesOf(COMMUNITY_ID);
		verify(communityRepository).deleteCommunityRow(COMMUNITY_ID);
	}
}
