package com.devclimb.comment;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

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
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.notification.NotificationEvent;
import com.devclimb.notification.NotificationKind;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.post.Post;
import com.devclimb.post.PostRepository;
import com.devclimb.puzzle.Puzzle;
import com.devclimb.puzzle.PuzzleDifficulty;
import com.devclimb.reaction.ReactionService;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.RoleService;
import com.devclimb.submission.SubmissionCardDTO;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.submission.SubmissionStatus;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.user.User;

// Test service comment/reply: mention và notification, quyền công khai/rộng tư,
// giới hạn 5000 ký tự, thảo luận puzzle và quyền xóa của moderator/admin.
@ExtendWith(MockitoExtension.class)
class CommentServiceTest {

	private static final int ROOT_POST_ID = 100;
	private static final int PARENT_COMMENT_ID = 200;
	private static final int COMMUNITY_ID = 10;
	private static final int ACTOR_ID = 5;
	private static final int PARENT_AUTHOR_ID = 7;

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
	private AttachmentCleanupService attachmentCleanupService;
	@Mock
	private NotificationPublisher notificationPublisher;
	@Mock
	private SubmissionRepository submissionRepository;

	@InjectMocks
	private CommentService commentService;

	private User actor;
	private User parentAuthor;
	private Community community;
	private Post rootPost;
	private Post parentComment;

	@BeforeEach
	void setUp() {
		actor = user(ACTOR_ID);
		parentAuthor = user(PARENT_AUTHOR_ID);
		community = community(COMMUNITY_ID, "algorithms", true, 3);

		rootPost = new Post(parentAuthor, community, "Root post", "Body");
		ReflectionTestUtils.setField(rootPost, "id", ROOT_POST_ID);
		parentComment = Post.comment(parentAuthor, community, rootPost, "Parent comment");
		ReflectionTestUtils.setField(parentComment, "id", PARENT_COMMENT_ID);

		when(authenticationService.findCurrentUser(any())).thenReturn(actor);
		lenient().when(postRepository.findById(ROOT_POST_ID)).thenReturn(Optional.of(rootPost));
		lenient().when(postRepository.findById(PARENT_COMMENT_ID)).thenReturn(Optional.of(parentComment));
		lenient().when(communityRepository.findById(COMMUNITY_ID)).thenReturn(Optional.of(community));
		lenient().when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(anyInt(),
				eq(COMMUNITY_ID))).thenReturn(true);
		lenient().when(roleService.displayRolesByMemberOf(COMMUNITY_ID)).thenReturn(Map.of());
		lenient().when(reactionService.summariesFor(anyCollection(), anyInt())).thenReturn(Map.of());
		lenient().when(postRepository.countThreadRepliesByRootCommentIds(anyList())).thenReturn(List.of());
	}

	private void givenSavedCommentGetsAnId() {
		when(postRepository.save(any(Post.class))).thenAnswer(invocation -> {
			Post saved = invocation.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 300);
			return saved;
		});
	}

	@Test
	void createReplyWithMentionNotifiesMentionedUserOnce() {
		givenSavedCommentGetsAnId();

		commentService.create(firebaseUser(), ROOT_POST_ID,
				new CreateCommentRequest("thanks @[B](u:7)", PARENT_COMMENT_ID));

		ArgumentCaptor<NotificationEvent> published = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher, atLeastOnce()).publish(published.capture());
		assertThat(published.getAllValues()).filteredOn(event -> event.kind() == NotificationKind.COMMENT_MENTION)
				.singleElement().satisfies(event -> {
					assertThat(event.recipientIds()).containsExactly(PARENT_AUTHOR_ID);
					assertThat(event.communityId()).isEqualTo(COMMUNITY_ID);
					assertThat(event.postId()).isEqualTo(ROOT_POST_ID);
				});
		// Người đã được mention trực tiếp không nhận thêm thông báo reply trùng.
		assertThat(published.getAllValues()).noneMatch(event -> event.kind() == NotificationKind.COMMENT_REPLY);
	}

	@Test
	void createReplyWithoutMentionNotifiesParentAuthor() {
		givenSavedCommentGetsAnId();

		commentService.create(firebaseUser(), ROOT_POST_ID,
				new CreateCommentRequest("thanks for the explanation", PARENT_COMMENT_ID));

		ArgumentCaptor<NotificationEvent> published = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher).publish(published.capture());
		NotificationEvent event = published.getValue();
		assertThat(event.kind()).isEqualTo(NotificationKind.COMMENT_REPLY);
		assertThat(event.recipientIds()).containsExactly(PARENT_AUTHOR_ID);
		assertThat(event.postId()).isEqualTo(ROOT_POST_ID);
	}

	@Test
	void createTopLevelCommentWithMentionDoesNotSendReplyEvent() {
		givenSavedCommentGetsAnId();

		commentService.create(firebaseUser(), ROOT_POST_ID, new CreateCommentRequest("@[B](u:7) hello", null));

		ArgumentCaptor<NotificationEvent> published = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher).publish(published.capture());
		assertThat(published.getValue().kind()).isEqualTo(NotificationKind.COMMENT_MENTION);
	}

	@Test
	void createTopLevelCommentWithoutMentionPublishesNothing() {
		givenSavedCommentGetsAnId();

		commentService.create(firebaseUser(), ROOT_POST_ID, new CreateCommentRequest("plain comment", null));

		verifyNoInteractions(notificationPublisher);
	}

	@Test
	void updateWithNewMentionNotifiesOnlyTheNewUser() {
		Post ownComment = Post.comment(actor, community, rootPost, "hi @[B](u:7)");
		ReflectionTestUtils.setField(ownComment, "id", PARENT_COMMENT_ID);
		when(postRepository.findById(PARENT_COMMENT_ID)).thenReturn(Optional.of(ownComment));
		when(postRepository.save(any(Post.class))).thenAnswer(invocation -> invocation.getArgument(0));

		commentService.update(firebaseUser(), PARENT_COMMENT_ID,
				new UpdateCommentRequest("hi @[B](u:7) and @[C](u:8)"));

		ArgumentCaptor<NotificationEvent> published = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher).publish(published.capture());
		NotificationEvent event = published.getValue();
		assertThat(event.kind()).isEqualTo(NotificationKind.COMMENT_MENTION);
		assertThat(event.recipientIds()).containsExactly(8);
	}

	@Test
	void updateWithoutNewMentionPublishesNothing() {
		Post ownComment = Post.comment(actor, community, rootPost, "hi @[B](u:7)");
		ReflectionTestUtils.setField(ownComment, "id", PARENT_COMMENT_ID);
		when(postRepository.findById(PARENT_COMMENT_ID)).thenReturn(Optional.of(ownComment));

		commentService.update(firebaseUser(), PARENT_COMMENT_ID, new UpdateCommentRequest("hi @[B](u:7)"));

		verifyNoInteractions(notificationPublisher);
		verify(postRepository, never()).save(any(Post.class));
	}

	@Test
	void mentioningNonMemberIsRejectedWithoutNotification() {
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(99, COMMUNITY_ID))
				.thenReturn(false);

		assertErrorCode(() -> commentService.create(firebaseUser(), ROOT_POST_ID,
				new CreateCommentRequest("@[Ghost](u:99)", null)), ErrorCode.MENTION_TARGET_INVALID);
		verifyNoInteractions(notificationPublisher);
		verify(postRepository, never()).save(any(Post.class));
	}

	@Test
	void createInPublicCommunityWorksForNonMember() {
		givenSavedCommentGetsAnId();
		lenient().when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(ACTOR_ID, COMMUNITY_ID))
				.thenReturn(false);

		commentService.create(firebaseUser(), ROOT_POST_ID, new CreateCommentRequest("hello from outside", null));

		verify(postRepository).save(any(Post.class));
	}

	@Test
	void createInPublicCommunityIsRejectedForUserBannedFromIt() {
		UserCommunity banned = mock(UserCommunity.class);
		when(banned.isBanned()).thenReturn(true);
		when(userCommunityRepository.findById(new UserCommunityId(ACTOR_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(banned));

		assertErrorCode(() -> commentService.create(firebaseUser(), ROOT_POST_ID,
				new CreateCommentRequest("hi", null)), ErrorCode.USER_BANNED);
		verify(postRepository, never()).save(any(Post.class));
	}

	@Test
	void createInPrivateCommunityStillRequiresMembership() {
		Community privateCommunity = community(COMMUNITY_ID, "secret", false, 3);
		Post privateRoot = new Post(parentAuthor, privateCommunity, "Root", "Body");
		ReflectionTestUtils.setField(privateRoot, "id", ROOT_POST_ID);
		when(postRepository.findById(ROOT_POST_ID)).thenReturn(Optional.of(privateRoot));
		when(communityRepository.findById(COMMUNITY_ID)).thenReturn(Optional.of(privateCommunity));
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(ACTOR_ID, COMMUNITY_ID))
				.thenReturn(false);

		assertErrorCode(() -> commentService.create(firebaseUser(), ROOT_POST_ID,
				new CreateCommentRequest("hi", null)), ErrorCode.NOT_A_MEMBER);
	}

	@Test
	void createRejectsCommentLongerThan5000Characters() {
		assertErrorCode(() -> commentService.create(firebaseUser(), ROOT_POST_ID,
				new CreateCommentRequest("a".repeat(5001), null)), ErrorCode.COMMENT_CONTENT_TOO_LONG);
		verify(postRepository, never()).save(any(Post.class));
	}

	@Test
	void createAcceptsCommentOfExactly5000Characters() {
		givenSavedCommentGetsAnId();

		commentService.create(firebaseUser(), ROOT_POST_ID, new CreateCommentRequest("a".repeat(5000), null));

		verify(postRepository).save(any(Post.class));
	}

	private static final int PUZZLE_ID = 40;
	private static final int PUZZLE_POST_ID = 400;

	// Bài thảo luận puzzle không có comm_id riêng; cộng đồng lấy từ puzzle.
	private Post givenPuzzleDiscussion() {
		Puzzle puzzle = new Puzzle(parentAuthor, community, PuzzleDifficulty.EASY, "Two sum", "Find two numbers");
		ReflectionTestUtils.setField(puzzle, "id", PUZZLE_ID);
		Post discussion = new Post(parentAuthor, puzzle, "How did you solve it?", "Body");
		ReflectionTestUtils.setField(discussion, "id", PUZZLE_POST_ID);
		lenient().when(postRepository.findById(PUZZLE_POST_ID)).thenReturn(Optional.of(discussion));
		return discussion;
	}

	private void givenActorSolvedPuzzle(boolean solved) {
		SubmissionStatus status = solved ? SubmissionStatus.ACCEPTED : SubmissionStatus.WRONG_ANSWER;
		when(submissionRepository.findCardsByUserAndPuzzle(ACTOR_ID, PUZZLE_ID))
				.thenReturn(List.of(new SubmissionCardDTO(status, 1, null, "code")));
	}

	@Test
	void createOnPuzzleDiscussionRequiresAcceptedSubmission() {
		givenPuzzleDiscussion();
		givenActorSolvedPuzzle(false);

		assertErrorCode(() -> commentService.create(firebaseUser(), PUZZLE_POST_ID,
				new CreateCommentRequest("hi", null)), ErrorCode.PUZZLE_DISCUSSION_LOCKED);
		verify(postRepository, never()).save(any(Post.class));
	}

	@Test
	void listOnPuzzleDiscussionRequiresAcceptedSubmission() {
		givenPuzzleDiscussion();
		givenActorSolvedPuzzle(false);

		assertErrorCode(() -> commentService.listTopLevel(firebaseUser(), PUZZLE_POST_ID, null, null),
				ErrorCode.PUZZLE_DISCUSSION_LOCKED);
	}

	@Test
	void createOnPuzzleDiscussionKeepsPuzzleOnTheComment() {
		givenPuzzleDiscussion();
		givenActorSolvedPuzzle(true);
		givenSavedCommentGetsAnId();

		commentService.create(firebaseUser(), PUZZLE_POST_ID, new CreateCommentRequest("nice approach", null));

		ArgumentCaptor<Post> saved = ArgumentCaptor.forClass(Post.class);
		verify(postRepository).save(saved.capture());
		assertThat(saved.getValue().getPuzzle().getId()).isEqualTo(PUZZLE_ID);
		assertThat(saved.getValue().getParent().getId()).isEqualTo(PUZZLE_POST_ID);
		verifyNoInteractions(notificationPublisher);
	}

	@Test
	void puzzleReplyNotificationLinksToThePuzzleDiscussion() {
		Post discussion = givenPuzzleDiscussion();
		givenActorSolvedPuzzle(true);
		givenSavedCommentGetsAnId();
		Post puzzleComment = Post.puzzleComment(parentAuthor, discussion, discussion, "first");
		ReflectionTestUtils.setField(puzzleComment, "id", PARENT_COMMENT_ID);
		when(postRepository.findById(PARENT_COMMENT_ID)).thenReturn(Optional.of(puzzleComment));

		commentService.create(firebaseUser(), PUZZLE_POST_ID, new CreateCommentRequest("agree", PARENT_COMMENT_ID));

		ArgumentCaptor<NotificationEvent> published = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher).publish(published.capture());
		assertThat(published.getValue().kind()).isEqualTo(NotificationKind.COMMENT_REPLY);
		assertThat(published.getValue().puzzleId()).isEqualTo(PUZZLE_ID);
		assertThat(published.getValue().postId()).isEqualTo(PUZZLE_POST_ID);
	}

	@Test
	void memberCanMentionMemberInPuzzleDiscussionAndNotificationIsPublishedOnce() {
		givenPuzzleDiscussion();
		givenActorSolvedPuzzle(true);
		givenSavedCommentGetsAnId();

		commentService.create(firebaseUser(), PUZZLE_POST_ID, new CreateCommentRequest("@[B](u:7) look", null));

		ArgumentCaptor<NotificationEvent> published = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher).publish(published.capture());
		NotificationEvent event = published.getValue();
		assertThat(event.kind()).isEqualTo(NotificationKind.COMMENT_MENTION);
		assertThat(event.recipientIds()).containsExactly(PARENT_AUTHOR_ID);
		assertThat(event.communityId()).isEqualTo(COMMUNITY_ID);
		assertThat(event.puzzleId()).isEqualTo(PUZZLE_ID);
	}

	@Test
	void nonMemberCannotMentionAnyoneInPuzzleDiscussion() {
		givenPuzzleDiscussion();
		givenActorSolvedPuzzle(true);
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(ACTOR_ID, COMMUNITY_ID))
				.thenReturn(false);

		assertErrorCode(() -> commentService.create(firebaseUser(), PUZZLE_POST_ID,
				new CreateCommentRequest("@[B](u:7) look", null)), ErrorCode.MENTION_NOT_ALLOWED);
		verify(postRepository, never()).save(any(Post.class));
	}

	@Test
	void mentionedNonMemberIsRejectedInPuzzleDiscussion() {
		givenPuzzleDiscussion();
		givenActorSolvedPuzzle(true);
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(99, COMMUNITY_ID))
				.thenReturn(false);

		assertErrorCode(() -> commentService.create(firebaseUser(), PUZZLE_POST_ID,
				new CreateCommentRequest("@[Ghost](u:99)", null)), ErrorCode.MENTION_TARGET_INVALID);
		verifyNoInteractions(notificationPublisher);
	}

	@Test
	void platformAdminDeletesOthersCommentOnPuzzleWithoutCommunityPermission() {
		Post discussion = givenPuzzleDiscussion();
		Post puzzleComment = Post.puzzleComment(parentAuthor, discussion, discussion, "spam");
		ReflectionTestUtils.setField(puzzleComment, "id", PARENT_COMMENT_ID);
		when(postRepository.findById(PARENT_COMMENT_ID)).thenReturn(Optional.of(puzzleComment));
		when(postRepository.findCommentSubtreeIds(PARENT_COMMENT_ID)).thenReturn(List.of(PARENT_COMMENT_ID));
		ReflectionTestUtils.setField(actor, "admin", true);

		commentService.delete(firebaseUser(), PARENT_COMMENT_ID);

		verify(postRepository).deleteAllByIdInBatch(List.of(PARENT_COMMENT_ID));
		verifyNoInteractions(communityAccessService);
	}

	@Test
	void communityModeratorDeletesOthersCommentOnPuzzle() {
		Post discussion = givenPuzzleDiscussion();
		Post puzzleComment = Post.puzzleComment(parentAuthor, discussion, discussion, "spam");
		ReflectionTestUtils.setField(puzzleComment, "id", PARENT_COMMENT_ID);
		when(postRepository.findById(PARENT_COMMENT_ID)).thenReturn(Optional.of(puzzleComment));
		when(postRepository.findCommentSubtreeIds(PARENT_COMMENT_ID)).thenReturn(List.of(PARENT_COMMENT_ID));

		commentService.delete(firebaseUser(), PARENT_COMMENT_ID);

		verify(communityAccessService).requirePermission(ACTOR_ID, COMMUNITY_ID,
				com.devclimb.role.CommunityPermission.REMOVE_CONTENT);
		verify(postRepository).deleteAllByIdInBatch(List.of(PARENT_COMMENT_ID));
	}
}
