package com.devclimb.integration;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.membership;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.moderation.BanService;
import com.devclimb.moderation.CommunityWarn;
import com.devclimb.moderation.CommunityWarnRepository;
import com.devclimb.moderation.WarnRequest;
import com.devclimb.moderation.WarnService;
import com.devclimb.notification.NotificationEvent;
import com.devclimb.notification.NotificationKind;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.post.CreatePostRequest;
import com.devclimb.post.PostRepository;
import com.devclimb.post.PostService;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.reaction.ReactionService;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.RoleRepository;
import com.devclimb.role.RoleService;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.upload.PostAttachmentUploadService;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

// KH-CS-02. WarnService, BanService, CommunityAccessService và PostService là các lớp thật nối với nhau; chỉ repository
// là giả nhưng có trạng thái (membership và cảnh cáo được lưu lại trong bộ nhớ), nên kết quả của lần cảnh cáo này
// là đầu vào của lần sau như trong database thật.
@Tag("integration")
class CommunityWarnToBanFlowTest {

	private static final int COMMUNITY_ID = 10;
	private static final int OWNER_ID = 1;
	private static final int MEMBER_ID = 2;
	private static final int BYSTANDER_ID = 3;
	private static final int MAXIMUM_WARNS = 2;

	private final AuthenticatedFirebaseUser ownerLogin = new AuthenticatedFirebaseUser("firebase-1", "owner@example.com",
			"owner", null, true, "password");
	private final AuthenticatedFirebaseUser memberLogin = new AuthenticatedFirebaseUser("firebase-2",
			"user2@example.com", "user2", null, true, "password");
	private final AuthenticatedFirebaseUser bystanderLogin = new AuthenticatedFirebaseUser("firebase-3",
			"user3@example.com", "user3", null, true, "password");

	private final Map<UserCommunityId, UserCommunity> memberships = new HashMap<>();
	private final List<CommunityWarn> warns = new ArrayList<>();
	private WarnService warnService;
	private BanService banService;
	private PostService postService;
	private NotificationPublisher notificationPublisher;
	private RoleService roleService;
	private PostRepository postRepository;

	@BeforeEach
	void givenACommunityWithRealModerationServices() {
		Community community = community(COMMUNITY_ID, "algorithms", true, MAXIMUM_WARNS);
		CommunityRepository communityRepository = mock(CommunityRepository.class);
		when(communityRepository.findByNameAndActiveTrue("algorithms")).thenReturn(Optional.of(community));
		when(communityRepository.findById(COMMUNITY_ID)).thenReturn(Optional.of(community));

		UserCommunityRepository userCommunityRepository = mock(UserCommunityRepository.class);
		when(userCommunityRepository.findById(any(UserCommunityId.class)))
				.thenAnswer(call -> Optional.ofNullable(memberships.get(call.<UserCommunityId>getArgument(0))));
		when(userCommunityRepository.save(any(UserCommunity.class))).thenAnswer(call -> {
			UserCommunity saved = call.getArgument(0);
			memberships.put(saved.getId(), saved);
			return saved;
		});
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(anyInt(), anyInt()))
				.thenAnswer(call -> {
					UserCommunity found = memberships
							.get(new UserCommunityId(call.<Integer>getArgument(0), call.<Integer>getArgument(1)));
					return found != null && found.isMember();
				});
		addMembership(membership(OWNER_ID, COMMUNITY_ID, true));
		addMembership(membership(MEMBER_ID, COMMUNITY_ID, false));
		addMembership(membership(BYSTANDER_ID, COMMUNITY_ID, false));

		CommunityWarnRepository communityWarnRepository = mock(CommunityWarnRepository.class);
		when(communityWarnRepository.save(any(CommunityWarn.class))).thenAnswer(call -> {
			CommunityWarn saved = call.getArgument(0);
			warns.add(saved);
			return saved;
		});
		when(communityWarnRepository.countByCommunityIdAndUserIdAndEndDateAfter(anyInt(), anyInt(), any(Instant.class)))
				.thenAnswer(call -> warns.stream()
						.filter(warn -> warn.getCommunityId().equals(call.<Integer>getArgument(0))
								&& warn.getUserId().equals(call.<Integer>getArgument(1))
								&& warn.getEndDate().isAfter(call.<Instant>getArgument(2)))
						.count());

		AuthenticationService authenticationService = mock(AuthenticationService.class);
		when(authenticationService.findCurrentUser(ownerLogin)).thenReturn(user(OWNER_ID));
		when(authenticationService.findCurrentUser(memberLogin)).thenReturn(user(MEMBER_ID));
		when(authenticationService.findCurrentUser(bystanderLogin)).thenReturn(user(BYSTANDER_ID));

		// Chủ cộng đồng được cấp mọi quyền trong CommunityAccessService; thành viên thường không có vai trò nào.
		RoleRepository roleRepository = mock(RoleRepository.class);
		CommunityAccessService communityAccessService = new CommunityAccessService(userCommunityRepository,
				roleRepository);

		notificationPublisher = mock(NotificationPublisher.class);
		roleService = mock(RoleService.class);
		postRepository = mock(PostRepository.class);
		when(postRepository.save(any())).thenAnswer(call -> call.getArgument(0));
		AttachmentCleanupService attachmentCleanupService = mock(AttachmentCleanupService.class);

		banService = new BanService(communityRepository, userCommunityRepository, authenticationService,
				communityAccessService, roleService, postRepository, attachmentCleanupService, notificationPublisher);
		warnService = new WarnService(communityRepository, communityWarnRepository, authenticationService,
				communityAccessService, banService, postRepository, mock(UserRepository.class),
				attachmentCleanupService, notificationPublisher);
		postService = new PostService(postRepository, communityRepository, userCommunityRepository,
				mock(PuzzleRepository.class), mock(SubmissionRepository.class), authenticationService,
				communityAccessService, roleService, mock(ReactionService.class), mock(AttachmentRepository.class),
				mock(PostAttachmentUploadService.class), attachmentCleanupService, notificationPublisher);
	}

	private void addMembership(UserCommunity membership) {
		memberships.put(membership.getId(), membership);
	}

	private UserCommunity membershipOf(int userId) {
		return memberships.get(new UserCommunityId(userId, COMMUNITY_ID));
	}

	private void warnMember(String reason) {
		warnService.warn(ownerLogin, "algorithms", MEMBER_ID, new WarnRequest(reason, 30));
	}

	@Test
	void warningsUpToTheLimitKeepTheMemberAndThePostThatExceedsItBansThem() {
		warnMember("Warn one");
		warnMember("Warn two");

		assertThat(membershipOf(MEMBER_ID).isMember()).isTrue();
		assertThat(membershipOf(MEMBER_ID).isBanned()).isFalse();

		var result = warnService.warn(ownerLogin, "algorithms", MEMBER_ID, new WarnRequest("Warn three", 30));

		assertThat(result.activeWarns()).isEqualTo(3);
		assertThat(result.maxWarns()).isEqualTo(MAXIMUM_WARNS);
		assertThat(result.banned()).isTrue();
		assertThat(membershipOf(MEMBER_ID).isBanned()).isTrue();
		assertThat(membershipOf(MEMBER_ID).isMember()).isFalse();
	}

	@Test
	void automaticBanClearsRolesDeletesPostsAndNotifiesTheMember() {
		warnMember("Warn one");
		warnMember("Warn two");
		warnMember("Warn three");

		verify(roleService).clearRolesOf(MEMBER_ID, COMMUNITY_ID);
		verify(postRepository).deleteByAuthorInCommunity(MEMBER_ID, COMMUNITY_ID);
		ArgumentCaptor<NotificationEvent> events = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher, org.mockito.Mockito.atLeastOnce()).publish(events.capture());
		assertThat(events.getAllValues()).extracting(NotificationEvent::kind).contains(NotificationKind.WARNED,
				NotificationKind.BANNED);
	}

	@Test
	void aBannedMemberCanNoLongerPostInTheCommunity() {
		postService.create(memberLogin, COMMUNITY_ID, new CreatePostRequest("Before", "Still a member"));
		warnMember("Warn one");
		warnMember("Warn two");
		warnMember("Warn three");

		assertErrorCode(() -> postService.create(memberLogin, COMMUNITY_ID, new CreatePostRequest("After", "Banned now")),
				ErrorCode.USER_BANNED);
	}

	@Test
	void aBannedMemberCannotBeMentionedButAnActiveMemberCan() {
		warnMember("Warn one");
		warnMember("Warn two");
		warnMember("Warn three");

		assertErrorCode(
				() -> postService.create(bystanderLogin, COMMUNITY_ID,
						new CreatePostRequest("Hi", "Hello @[user2](u:" + MEMBER_ID + ")")),
				ErrorCode.MENTION_TARGET_INVALID);
		postService.create(ownerLogin, COMMUNITY_ID,
				new CreatePostRequest("Hi", "Hello @[user3](u:" + BYSTANDER_ID + ")"));
	}

	@Test
	void aBannedMemberCannotBeWarnedAgainAndOthersAreUntouched() {
		warnMember("Warn one");
		warnMember("Warn two");
		warnMember("Warn three");

		assertThat(membershipOf(BYSTANDER_ID).isMember()).isTrue();
		assertThat(membershipOf(OWNER_ID).isMember()).isTrue();
		assertErrorCode(() -> warnMember("Warn four"), ErrorCode.MEMBER_NOT_FOUND);
	}

	@Test
	void unbanningDoesNotBringTheMemberBackUntilTheyJoinAgain() {
		warnMember("Warn one");
		warnMember("Warn two");
		warnMember("Warn three");

		banService.unban(ownerLogin, "algorithms", MEMBER_ID);

		assertThat(membershipOf(MEMBER_ID).isBanned()).isFalse();
		assertThat(membershipOf(MEMBER_ID).isMember()).isFalse();
		assertErrorCode(() -> postService.create(memberLogin, COMMUNITY_ID, new CreatePostRequest("Hi", "Back?")),
				ErrorCode.NOT_A_MEMBER);
	}

	@Test
	void anOrdinaryMemberCannotWarnOrBanAnyoneAndTheOwnerCannotBeModerated() {
		assertErrorCode(() -> warnService.warn(bystanderLogin, "algorithms", MEMBER_ID, new WarnRequest("No", 30)),
				ErrorCode.PERMISSION_DENIED);
		assertErrorCode(() -> banService.ban(bystanderLogin, "algorithms", MEMBER_ID), ErrorCode.PERMISSION_DENIED);
		assertErrorCode(() -> warnService.warn(ownerLogin, "algorithms", OWNER_ID, new WarnRequest("Self", 30)),
				ErrorCode.MEMBER_PROTECTED);

		assertThat(membershipOf(MEMBER_ID).isMember()).isTrue();
		assertThat(warns).isEmpty();
	}

	@Test
	void anExpiredWarningNoLongerCountsTowardsTheLimit() {
		Instant now = Instant.now();
		warns.add(new CommunityWarn(MEMBER_ID, OWNER_ID, COMMUNITY_ID, "Old", now.minusSeconds(86400L * 120),
				now.minusSeconds(86400L * 30)));
		warns.add(new CommunityWarn(MEMBER_ID, OWNER_ID, COMMUNITY_ID, "Old two", now.minusSeconds(86400L * 120),
				now.minusSeconds(86400L * 30)));

		var result = warnService.warn(ownerLogin, "algorithms", MEMBER_ID, new WarnRequest("Fresh", 30));

		assertThat(result.activeWarns()).isEqualTo(1);
		assertThat(result.banned()).isFalse();
		assertThat(membershipOf(MEMBER_ID).isMember()).isTrue();
	}

	@Test
	void warningsFromAnotherCommunityDoNotCountTowardsTheLimit() {
		Instant now = Instant.now();
		for (int index = 0; index < 5; index++) {
			warns.add(new CommunityWarn(MEMBER_ID, OWNER_ID, COMMUNITY_ID + 1, "Elsewhere " + index, now,
					now.plusSeconds(86400L * 30)));
		}

		var result = warnService.warn(ownerLogin, "algorithms", MEMBER_ID, new WarnRequest("Here", 30));

		assertThat(result.activeWarns()).isEqualTo(1);
		assertThat(result.banned()).isFalse();
		assertThat(membershipOf(MEMBER_ID).isMember()).isTrue();
	}
}
