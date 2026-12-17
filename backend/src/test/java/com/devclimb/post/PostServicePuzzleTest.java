package com.devclimb.post;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.puzzle.Puzzle;
import com.devclimb.puzzle.PuzzleDifficulty;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.reaction.ReactionService;
import com.devclimb.reaction.ReactionSummaryDTO;
import com.devclimb.reaction.ReactionType;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.MemberRoleDTO;
import com.devclimb.role.RoleService;
import com.devclimb.role.RoleType;
import com.devclimb.submission.SubmissionCardDTO;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.submission.SubmissionStatus;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.upload.PostAttachmentUploadService;
import com.devclimb.user.User;

// Test thảo luận puzzle: người dùng phải có submission ACCEPTED, quyền cộng đồng
// riêng tư, validation tiêu đề/nội dung và bài không gắn community.
@ExtendWith(MockitoExtension.class)
@Tag("unit")
class PostServicePuzzleTest {

	@Mock
	private PostRepository postRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private PuzzleRepository puzzleRepository;
	@Mock
	private SubmissionRepository submissionRepository;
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

	private PostService postService;
	private AuthenticatedFirebaseUser firebaseUser;
	private User viewer;
	private Community publicCommunity;
	private Community privateCommunity;

	@BeforeEach
	void setUp() {
		postService = new PostService(
				postRepository,
				communityRepository,
				userCommunityRepository,
				puzzleRepository,
				submissionRepository,
				authenticationService,
				communityAccessService,
				roleService,
				reactionService,
				attachmentRepository,
				postAttachmentUploadService,
				attachmentCleanupService,
				org.mockito.Mockito.mock(com.devclimb.notification.NotificationPublisher.class));

		firebaseUser = new AuthenticatedFirebaseUser("uid-1", "viewer@devclimb.dev", "Viewer", "", true, "password");
		viewer = createUser(1, "Viewer", "uid-1");
		publicCommunity = createCommunity(10, "algo-club", true);
		privateCommunity = createCommunity(20, "private-club", false);

		lenient().when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(viewer);
	}

	@Test
	void listForPuzzle_throwsPuzzleNotFound_whenPuzzleDoesNotExist() {
		when(puzzleRepository.findById(99)).thenReturn(Optional.empty());

		assertThatThrownBy(() -> postService.listForPuzzle(firebaseUser, 99, null))
				.isInstanceOf(ApiException.class)
				.extracting(ex -> ((ApiException) ex).getErrorCode())
				.isEqualTo(ErrorCode.PUZZLE_NOT_FOUND);
	}

	@Test
	void listForPuzzle_throwsNotAMember_whenPrivateCommunityAndNotMember() {
		Puzzle puzzle = createPuzzle(5, privateCommunity);
		when(puzzleRepository.findById(5)).thenReturn(Optional.of(puzzle));
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(1, 20)).thenReturn(false);

		assertThatThrownBy(() -> postService.listForPuzzle(firebaseUser, 5, null))
				.isInstanceOf(ApiException.class)
				.extracting(ex -> ((ApiException) ex).getErrorCode())
				.isEqualTo(ErrorCode.NOT_A_MEMBER);
	}

	@Test
	void listForPuzzle_throwsLocked_whenUserHasNoAcceptedSubmission() {
		Puzzle puzzle = createPuzzle(5, publicCommunity);
		when(puzzleRepository.findById(5)).thenReturn(Optional.of(puzzle));
		when(submissionRepository.findCardsByUserAndPuzzle(1, 5)).thenReturn(List.of(
				new SubmissionCardDTO(SubmissionStatus.WRONG_ANSWER, 12, Instant.now(), "code"),
				new SubmissionCardDTO(SubmissionStatus.TIME_LIMIT, 2000, Instant.now(), "code")));

		assertThatThrownBy(() -> postService.listForPuzzle(firebaseUser, 5, null))
				.isInstanceOf(ApiException.class)
				.extracting(ex -> ((ApiException) ex).getErrorCode())
				.isEqualTo(ErrorCode.PUZZLE_DISCUSSION_LOCKED);

		verify(postRepository, never()).findPuzzleDiscussions(any(), any(), any());
	}

	@Test
	void listForPuzzle_returnsPaginatedPostsWithNextCursor_whenMoreThanPageSizeExist() {
		Puzzle puzzle = createPuzzle(5, publicCommunity);
		when(puzzleRepository.findById(5)).thenReturn(Optional.of(puzzle));
		when(submissionRepository.findCardsByUserAndPuzzle(1, 5)).thenReturn(List.of(
				new SubmissionCardDTO(SubmissionStatus.ACCEPTED, 15, Instant.now(), "ok")));

		// Tạo 21 bài (PAGE_SIZE = 20 + 1) để kiểm tra con trỏ cuộn vô hạn.
		List<PostDTO> fetched = new ArrayList<>();
		for (int i = 0; i < 21; i++) {
			int id = 200 - i;
			fetched.add(new PostDTO(id, null, 2, "Author", "", "Title " + id, "Body", Instant.now(), null, false));
		}
		when(postRepository.findPuzzleDiscussions(5, Integer.MAX_VALUE, PageRequest.of(0, 21))).thenReturn(fetched);
		MemberRoleDTO modRole = new MemberRoleDTO(7, "Moderator", "#2554e8", RoleType.CUSTOM);
		when(roleService.displayRolesByMemberOf(10)).thenReturn(Map.of(2, modRole));
		when(reactionService.summariesFor(any(), eq(1))).thenReturn(Map.of(200, new ReactionSummaryDTO(4, 0, ReactionType.LIKE)));

		PostPageDTO page = postService.listForPuzzle(firebaseUser, 5, null);

		assertThat(page.posts()).hasSize(20);
		assertThat(page.nextCursor()).isEqualTo(181);
		assertThat(page.posts().get(0).author().role()).isEqualTo(modRole);
		assertThat(page.posts().get(0).reaction().upvotes()).isEqualTo(4);
	}

	@Test
	void listForPuzzle_skipsRoleLookupWhenPuzzleHasNoCommunity_andReturnsNullNextCursorOnLastPage() {
		Puzzle puzzle = createPuzzle(5, null);
		when(puzzleRepository.findById(5)).thenReturn(Optional.of(puzzle));
		when(submissionRepository.findCardsByUserAndPuzzle(1, 5)).thenReturn(List.of(
				new SubmissionCardDTO(SubmissionStatus.ACCEPTED, 10, Instant.now(), "ok")));
		PostDTO single = new PostDTO(50, null, 2, "Author", "", "Hint", "Use a map", Instant.now(), null, false);
		when(postRepository.findPuzzleDiscussions(5, 80, PageRequest.of(0, 21))).thenReturn(List.of(single));
		when(reactionService.summariesFor(List.of(50), 1)).thenReturn(Map.of());

		PostPageDTO page = postService.listForPuzzle(firebaseUser, 5, 80);

		assertThat(page.posts()).hasSize(1);
		assertThat(page.nextCursor()).isNull();
		verify(roleService, never()).displayRolesByMemberOf(any());
	}

	@Test
	void createForPuzzle_throwsLocked_whenUserHasNotSolvedPuzzle() {
		Puzzle puzzle = createPuzzle(5, publicCommunity);
		when(puzzleRepository.findById(5)).thenReturn(Optional.of(puzzle));
		when(submissionRepository.findCardsByUserAndPuzzle(1, 5)).thenReturn(List.of());

		assertThatThrownBy(() -> postService.createForPuzzle(firebaseUser, 5, new CreatePostRequest("Hi", "Body")))
				.isInstanceOf(ApiException.class)
				.extracting(ex -> ((ApiException) ex).getErrorCode())
				.isEqualTo(ErrorCode.PUZZLE_DISCUSSION_LOCKED);

		verify(postRepository, never()).save(any());
	}

	@Test
	void createForPuzzle_validatesContentAndTitle_andSavesPostWithoutCommunity() {
		Puzzle puzzle = createPuzzle(5, publicCommunity);
		when(puzzleRepository.findById(5)).thenReturn(Optional.of(puzzle));
		when(submissionRepository.findCardsByUserAndPuzzle(1, 5)).thenReturn(List.of(
				new SubmissionCardDTO(SubmissionStatus.ACCEPTED, 10, Instant.now(), "ok")));
		when(roleService.displayRolesByMemberOf(10)).thenReturn(Map.of());
		when(reactionService.summariesFor(any(), eq(1))).thenReturn(Map.of());
		when(postRepository.save(any(Post.class))).thenAnswer(invocation -> {
			Post saved = invocation.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 301);
			return saved;
		});

		PostDTO created = postService.createForPuzzle(firebaseUser, 5, new CreatePostRequest("   ", "  O(n) solution  "));

		ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
		verify(postRepository).save(captor.capture());
		Post persisted = captor.getValue();
		assertThat(persisted.getCommunity()).isNull();
		assertThat(persisted.getPuzzle()).isSameAs(puzzle);
		assertThat(persisted.getTitle()).isNull();
		assertThat(persisted.getContent()).isEqualTo("O(n) solution");
		assertThat(created.id()).isEqualTo(301);
		assertThat(created.communityId()).isNull();
	}

	@Test
	void createForPuzzle_rejectsMentionsBecausePuzzleDiscussionsArePrivate() {
		Puzzle puzzle = createPuzzle(5, publicCommunity);
		when(puzzleRepository.findById(5)).thenReturn(Optional.of(puzzle));
		when(submissionRepository.findCardsByUserAndPuzzle(1, 5)).thenReturn(List.of(
				new SubmissionCardDTO(SubmissionStatus.ACCEPTED, 10, Instant.now(), "ok")));

		assertThatThrownBy(() -> postService.createForPuzzle(firebaseUser, 5,
				new CreatePostRequest("Hi", "cc @[Viewer](u:1)")))
				.isInstanceOf(ApiException.class)
				.extracting(ex -> ((ApiException) ex).getErrorCode())
				.isEqualTo(ErrorCode.MENTION_NOT_SUPPORTED);
		verify(postRepository, never()).save(any());
	}

	@Test
	void createForPuzzle_withoutCommunityStoresPostAndSkipsRoleLookup() {
		Puzzle puzzle = createPuzzle(6, null);
		when(puzzleRepository.findById(6)).thenReturn(Optional.of(puzzle));
		when(submissionRepository.findCardsByUserAndPuzzle(1, 6)).thenReturn(List.of(
				new SubmissionCardDTO(SubmissionStatus.ACCEPTED, 10, Instant.now(), "ok")));
		when(reactionService.summariesFor(any(), eq(1))).thenReturn(Map.of());
		when(postRepository.save(any(Post.class))).thenAnswer(invocation -> {
			Post saved = invocation.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 302);
			return saved;
		});

		PostDTO created = postService.createForPuzzle(firebaseUser, 6, new CreatePostRequest("Title", "Body"));

		assertThat(created.communityId()).isNull();
		verify(roleService, never()).displayRolesByMemberOf(any());
	}

	@Test
	void createForPuzzle_privateCommunityMemberCanPost() {
		Puzzle puzzle = createPuzzle(7, privateCommunity);
		when(puzzleRepository.findById(7)).thenReturn(Optional.of(puzzle));
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(1, 20)).thenReturn(true);
		when(submissionRepository.findCardsByUserAndPuzzle(1, 7)).thenReturn(List.of(
				new SubmissionCardDTO(SubmissionStatus.ACCEPTED, 10, Instant.now(), "ok")));
		when(roleService.displayRolesByMemberOf(20)).thenReturn(Map.of());
		when(reactionService.summariesFor(any(), eq(1))).thenReturn(Map.of());
		when(postRepository.save(any(Post.class))).thenAnswer(invocation -> {
			Post saved = invocation.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 303);
			return saved;
		});

		PostDTO created = postService.createForPuzzle(firebaseUser, 7, new CreatePostRequest("Title", "Body"));

		assertThat(created.id()).isEqualTo(303);
		// DTO của bài thảo luận puzzle luôn không gắn communityId, dù bài thuộc cộng đồng private.
		assertThat(created.communityId()).isNull();
	}

	@Test
	void createForPuzzle_throwsEmptyContent_whenBlank() {
		Puzzle puzzle = createPuzzle(5, publicCommunity);
		when(puzzleRepository.findById(5)).thenReturn(Optional.of(puzzle));
		when(submissionRepository.findCardsByUserAndPuzzle(1, 5)).thenReturn(List.of(
				new SubmissionCardDTO(SubmissionStatus.ACCEPTED, 10, Instant.now(), "ok")));

		assertThatThrownBy(() -> postService.createForPuzzle(firebaseUser, 5, new CreatePostRequest("Title", "   ")))
				.isInstanceOf(ApiException.class)
				.extracting(ex -> ((ApiException) ex).getErrorCode())
				.isEqualTo(ErrorCode.POST_CONTENT_EMPTY);
	}

	@Test
	void setPinned_andDelete_enforcePuzzlePostPermissions() {
		Puzzle puzzle = createPuzzle(5, publicCommunity);
		User otherUser = createUser(2, "Other", "uid-2");
		Post puzzlePost = new Post(otherUser, puzzle, "Title", "Body");
		ReflectionTestUtils.setField(puzzlePost, "id", 77);
		when(postRepository.findById(77)).thenReturn(Optional.of(puzzlePost));

		assertThatThrownBy(() -> postService.setPinned(firebaseUser, 77, true))
				.isInstanceOf(ApiException.class)
				.extracting(ex -> ((ApiException) ex).getErrorCode())
				.isEqualTo(ErrorCode.POST_FORBIDDEN);

		assertThatThrownBy(() -> postService.delete(firebaseUser, 77))
				.isInstanceOf(ApiException.class)
				.extracting(ex -> ((ApiException) ex).getErrorCode())
				.isEqualTo(ErrorCode.POST_FORBIDDEN);

		Post ownPuzzlePost = new Post(viewer, puzzle, "My Title", "My Body");
		ReflectionTestUtils.setField(ownPuzzlePost, "id", 78);
		when(postRepository.findById(78)).thenReturn(Optional.of(ownPuzzlePost));

		postService.delete(firebaseUser, 78);
		verify(attachmentCleanupService).removeFilesOfPost(78);
		verify(postRepository).delete(ownPuzzlePost);
	}

	private User createUser(Integer id, String name, String uid) {
		User user = new User(name.toLowerCase() + "@devclimb.dev", name, uid, "");
		ReflectionTestUtils.setField(user, "id", id);
		return user;
	}

	private Community createCommunity(Integer id, String name, boolean isPublic) {
		Community community = new Community(name, "shoutout", isPublic, "", "");
		ReflectionTestUtils.setField(community, "id", id);
		return community;
	}

	private Puzzle createPuzzle(Integer id, Community community) {
		User setter = createUser(99, "Setter", "uid-99");
		Puzzle puzzle = new Puzzle(setter, community, PuzzleDifficulty.EASY, "Two Sum", "Find pair");
		ReflectionTestUtils.setField(puzzle, "id", id);
		return puzzle;
	}
}
