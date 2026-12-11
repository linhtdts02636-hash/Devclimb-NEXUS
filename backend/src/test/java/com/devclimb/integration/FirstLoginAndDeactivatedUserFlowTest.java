package com.devclimb.integration;

import static com.devclimb.support.TestData.assertErrorCode;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.admin.SystemWarnRepository;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.post.CreatePostRequest;
import com.devclimb.post.PostRepository;
import com.devclimb.post.PostService;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.reaction.ReactionService;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.RoleService;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.upload.PostAttachmentUploadService;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

// KH-CS-03. AuthenticationService thật đồng bộ tài khoản vào bảng users (UserRepository giả), và PostService thật dùng
// chính nó làm cổng chặn: tài khoản user_isactive = false không thể thực hiện thao tác ghi.
@Tag("integration")
class FirstLoginAndDeactivatedUserFlowTest {

	private static final int COMMUNITY_ID = 10;

	private UserRepository userRepository;
	private AuthenticationService authenticationService;
	private PostRepository postRepository;
	private PostService postService;

	@BeforeEach
	void givenRealAuthenticationBehindPostService() {
		userRepository = mock(UserRepository.class);
		authenticationService = new AuthenticationService(userRepository, mock(SystemWarnRepository.class));
		postRepository = mock(PostRepository.class);
		postService = new PostService(postRepository, mock(CommunityRepository.class),
				mock(UserCommunityRepository.class), mock(PuzzleRepository.class), mock(SubmissionRepository.class),
				authenticationService, mock(CommunityAccessService.class), mock(RoleService.class),
				mock(ReactionService.class), mock(AttachmentRepository.class), mock(PostAttachmentUploadService.class),
				mock(AttachmentCleanupService.class), mock(NotificationPublisher.class));
	}

	private static AuthenticatedFirebaseUser newcomer() {
		return new AuthenticatedFirebaseUser("uid-new", "  New.Climber@Example.COM ", "New Climber",
				"https://img.example/a.png", true, "password");
	}

	private static User existingUser(boolean active) {
		User user = new User("old@example.com", "oldclimber", "uid-old", null);
		ReflectionTestUtils.setField(user, "id", 7);
		ReflectionTestUtils.setField(user, "active", active);
		return user;
	}

	private static AuthenticatedFirebaseUser oldTimer() {
		return new AuthenticatedFirebaseUser("uid-old", "old@example.com", "Old", null, true, "password");
	}

	@Test
	void firstSignInCreatesTheUserRowWithNormalizedEmailAndUniqueName() {
		when(userRepository.findByFirebaseUid("uid-new")).thenReturn(Optional.empty());
		when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

		User signedIn = authenticationService.signIn(newcomer());

		ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
		verify(userRepository).save(saved.capture());
		assertThat(saved.getValue().getEmail()).isEqualTo("new.climber@example.com");
		assertThat(saved.getValue().getName()).isEqualTo("New Climber");
		assertThat(saved.getValue().getFirebaseUid()).isEqualTo("uid-new");
		assertThat(saved.getValue().getImageUrl()).isEqualTo("https://img.example/a.png");
		assertThat(saved.getValue().isActive()).isTrue();
		assertThat(signedIn).isSameAs(saved.getValue());
	}

	@Test
	void takenDisplayNameGetsARandomSuffixSoTheRowStaysUnique() {
		when(userRepository.findByFirebaseUid("uid-new")).thenReturn(Optional.empty());
		when(userRepository.existsByNameIgnoreCase("New Climber")).thenReturn(true);
		when(userRepository.save(any(User.class))).thenAnswer(call -> call.getArgument(0));

		User signedIn = authenticationService.signIn(newcomer());

		assertThat(signedIn.getName()).matches("New Climber-\\d{4}");
	}

	@Test
	void secondSignInReusesTheExistingRowInsteadOfCreatingAnother() {
		when(userRepository.findByFirebaseUid("uid-old")).thenReturn(Optional.of(existingUser(true)));

		User signedIn = authenticationService.signIn(oldTimer());

		assertThat(signedIn.getId()).isEqualTo(7);
		verify(userRepository, never()).save(any());
	}

	@Test
	void passwordAccountWithUnverifiedEmailIsNotSyncedAtAll() {
		AuthenticatedFirebaseUser unverified = new AuthenticatedFirebaseUser("uid-new", "new@example.com", "New", null,
				false, "password");

		assertErrorCode(() -> authenticationService.signIn(unverified), ErrorCode.EMAIL_NOT_VERIFIED);

		verify(userRepository, never()).save(any());
	}

	@Test
	void deactivatedUserCannotSignIn() {
		when(userRepository.findByFirebaseUid("uid-old")).thenReturn(Optional.of(existingUser(false)));

		assertErrorCode(() -> authenticationService.signIn(oldTimer()), ErrorCode.ACCOUNT_DISABLED);
		assertErrorCode(() -> authenticationService.findCurrentUser(oldTimer()), ErrorCode.ACCOUNT_DISABLED);
	}

	@Test
	void deactivatedUserCannotWriteAPostEvenWithAValidToken() {
		when(userRepository.findByFirebaseUid("uid-old")).thenReturn(Optional.of(existingUser(false)));

		assertErrorCode(() -> postService.create(oldTimer(), COMMUNITY_ID, new CreatePostRequest("t", "content")),
				ErrorCode.ACCOUNT_DISABLED);

		verify(postRepository, never()).save(any());
	}

	@Test
	void everyWritePathOfPostServiceStopsAtTheSameGuard() {
		when(userRepository.findByFirebaseUid("uid-old")).thenReturn(Optional.of(existingUser(false)));

		assertErrorCode(() -> postService.update(oldTimer(), 5, new com.devclimb.post.UpdatePostRequest("t", "c")),
				ErrorCode.ACCOUNT_DISABLED);
		assertErrorCode(() -> postService.delete(oldTimer(), 5), ErrorCode.ACCOUNT_DISABLED);
		assertErrorCode(() -> postService.setPinned(oldTimer(), 5, true), ErrorCode.ACCOUNT_DISABLED);

		verify(postRepository, never()).save(any());
		verify(postRepository, never()).delete(any());
	}

	@Test
	void reactivatedUserCanSignInAgain() {
		User user = existingUser(false);
		when(userRepository.findByFirebaseUid("uid-old")).thenReturn(Optional.of(user));
		assertErrorCode(() -> authenticationService.signIn(oldTimer()), ErrorCode.ACCOUNT_DISABLED);

		ReflectionTestUtils.setField(user, "active", true);

		assertThat(authenticationService.signIn(oldTimer()).getId()).isEqualTo(7);
	}
}
