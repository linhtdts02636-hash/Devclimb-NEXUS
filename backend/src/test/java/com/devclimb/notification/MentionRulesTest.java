package com.devclimb.notification;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.post.CreatePostRequest;
import com.devclimb.post.Post;
import com.devclimb.post.PostRepository;
import com.devclimb.post.PostService;
import com.devclimb.reaction.ReactionService;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.role.RoleService;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.upload.PostAttachmentUploadService;

// KH-U-03. Các cạnh của luật mention: ngưỡng 20 người, quyền @everyone / vai trò và lọc người không phải thành viên.
// Phần phân tích thẻ nằm ở Mentions; phần cưỡng chế nằm ở PostService.create nên được kiểm tra qua đó.
@ExtendWith(MockitoExtension.class)
@Tag("unit")
class MentionRulesTest {

	private static final int AUTHOR_ID = 1;
	private static final int COMMUNITY_ID = 10;

	@Mock
	private PostRepository postRepository;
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
	private ReactionService reactionService;
	@Mock
	private AttachmentRepository attachmentRepository;
	@Mock
	private PostAttachmentUploadService postAttachmentUploadService;
	@Mock
	private AttachmentCleanupService attachmentCleanupService;
	@Mock
	private NotificationPublisher notificationPublisher;
	@InjectMocks
	private PostService postService;

	@BeforeEach
	void givenAuthorWhoIsAMemberOfAnActiveCommunity() {
		lenient().when(authenticationService.findCurrentUser(any())).thenReturn(user(AUTHOR_ID));
		lenient().when(communityRepository.findById(COMMUNITY_ID))
				.thenReturn(Optional.of(community(COMMUNITY_ID, "algorithms", true, 3)));
		lenient().when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(AUTHOR_ID, COMMUNITY_ID))
				.thenReturn(true);
		lenient().when(postRepository.save(any(Post.class))).thenAnswer(call -> {
			Post post = call.getArgument(0);
			ReflectionTestUtils.setField(post, "id", 100);
			return post;
		});
	}

	private static String userMentions(int count) {
		return IntStream.rangeClosed(100, 99 + count).mapToObj(id -> "@[User" + id + "](u:" + id + ")")
				.collect(Collectors.joining(" "));
	}

	private void everyoneListedIsAMember(int count) {
		lenient().when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(anyInt(), anyInt()))
				.thenReturn(true);
	}

	@Test
	void exactlyTwentyUserMentionsAreAllowedAndEveryoneIsNotified() {
		everyoneListedIsAMember(20);

		postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", userMentions(Mentions.MAXIMUM_USER_MENTIONS), null));

		ArgumentCaptor<NotificationEvent> published = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher, org.mockito.Mockito.atLeastOnce()).publish(published.capture());
		assertThat(published.getAllValues()).anySatisfy(event -> {
			assertThat(event.kind()).isEqualTo(NotificationKind.MENTION);
			assertThat(event.recipientIds()).hasSize(Mentions.MAXIMUM_USER_MENTIONS);
		});
	}

	@Test
	void moreThanTwentyUserMentionsAreRejectedAndNothingIsSaved() {
		everyoneListedIsAMember(21);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", userMentions(Mentions.MAXIMUM_USER_MENTIONS + 1), null)),
				ErrorCode.MENTION_TARGET_INVALID);

		verify(postRepository, never()).save(any(Post.class));
		verify(notificationPublisher, never()).publish(any());
	}

	@Test
	void repeatedMentionOfTheSamePersonCountsOnce() {
		String content = IntStream.range(0, 30).mapToObj(index -> "@[An](u:7)").collect(Collectors.joining(" "));
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(7, COMMUNITY_ID)).thenReturn(true);

		postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest("Title", content, null));

		ArgumentCaptor<NotificationEvent> published = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher, org.mockito.Mockito.atLeastOnce()).publish(published.capture());
		assertThat(published.getAllValues()).anySatisfy(event -> assertThat(event.recipientIds()).containsExactly(7));
	}

	@Test
	void everyoneWithoutThePermissionIsRejectedBeforeAnythingIsSaved() {
		when(communityAccessService.hasPermission(AUTHOR_ID, COMMUNITY_ID, CommunityPermission.MENTION_EVERYONE))
				.thenReturn(false);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", "@[everyone](e:0) hello", null)), ErrorCode.MENTION_NOT_ALLOWED);

		verify(postRepository, never()).save(any(Post.class));
		verify(notificationPublisher, never()).publish(any());
	}

	@Test
	void mentioningARoleNeedsTheSamePermissionAsEveryone() {
		when(communityAccessService.hasPermission(AUTHOR_ID, COMMUNITY_ID, CommunityPermission.MENTION_EVERYONE))
				.thenReturn(false);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", "@[Mods](r:5) please look", null)), ErrorCode.MENTION_NOT_ALLOWED);
	}

	@Test
	void mentioningAnotherPersonNeverChecksTheBroadcastPermission() {
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(7, COMMUNITY_ID)).thenReturn(true);

		postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest("Title", "hi @[An](u:7)", null));

		verify(communityAccessService, never()).hasPermission(anyInt(), anyInt(), any());
	}

	@Test
	void nonMemberMentionIsRejectedEvenWhenOtherMentionsAreValid() {
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(7, COMMUNITY_ID)).thenReturn(true);
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(99, COMMUNITY_ID)).thenReturn(false);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", "@[An](u:7) and @[Bob](u:99)", null)), ErrorCode.MENTION_TARGET_INVALID);

		verify(notificationPublisher, never()).publish(any());
	}

	@Test
	void formerMemberWhoLeftTheCommunityCannotBeMentioned() {
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(8, COMMUNITY_ID)).thenReturn(false);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", "@[Left](u:8)", null)), ErrorCode.MENTION_TARGET_INVALID);
	}

	@Test
	void broadcastPermissionIsNeededOnlyForEveryoneOrRoles() {
		assertThat(Mentions.parse("@[everyone](e:0)").needsBroadcastPermission()).isTrue();
		assertThat(Mentions.parse("@[Mods](r:5)").needsBroadcastPermission()).isTrue();
		assertThat(Mentions.parse("@[An](u:7)").needsBroadcastPermission()).isFalse();
		assertThat(Mentions.parse("no mention").needsBroadcastPermission()).isFalse();
	}

	@Test
	void malformedTokensAreIgnored() {
		assertThat(Mentions.parse("@[](u:7)").isEmpty()).isTrue();
		assertThat(Mentions.parse("@[An](x:7)").isEmpty()).isTrue();
		assertThat(Mentions.parse("@[An](u:)").isEmpty()).isTrue();
		assertThat(Mentions.parse("@[" + "a".repeat(51) + "](u:7)").isEmpty()).isTrue();
	}

	@Test
	void duplicateIdsCollapseAndKeepFirstSeenOrder() {
		Mentions mentions = Mentions.parse("@[B](u:9) @[A](u:3) @[B again](u:9)");

		assertThat(mentions.userIdList()).containsExactly(9, 3);
		assertThat(List.copyOf(mentions.userIds())).hasSize(2);
	}
}
