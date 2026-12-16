package com.devclimb.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.achievement.AchievementRepository;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.contest.ContestRepository;
import com.devclimb.contest.ContestService;
import com.devclimb.contest.UserContestRepository;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.puzzle.PuzzleService;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.upload.ImageUploadService;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
class UserProfileFollowTest {

	@Mock
	private UserRepository userRepository;
	@Mock
	private FollowRepository followRepository;
	@Mock
	private SubmissionRepository submissionRepository;
	@Mock
	private PuzzleRepository puzzleRepository;
	@Mock
	private PuzzleService puzzleService;
	@Mock
	private UserContestRepository userContestRepository;
	@Mock
	private ContestRepository contestRepository;
	@Mock
	private ContestService contestService;
	@Mock
	private AchievementRepository achievementRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private ImageUploadService imageUploadService;

	private UserProfileService userProfileService;
	private final com.devclimb.notification.NotificationPublisher notificationPublisher = org.mockito.Mockito
			.mock(com.devclimb.notification.NotificationPublisher.class);

	@BeforeEach
	void setUp() {
		userProfileService = new UserProfileService(
				userRepository,
				followRepository,
				submissionRepository,
				puzzleRepository,
				puzzleService,
				userContestRepository,
				contestRepository,
				contestService,
				achievementRepository,
				authenticationService,
				imageUploadService,
				notificationPublisher);
	}

	@Test
	void getProfile_returnsRealFollowCountsAndViewerFollowingState() {
		User target = new User("bob@example.com", "bob", "uid-bob", null);
		ReflectionTestUtils.setField(target, "id", 20);
		User viewer = new User("alice@example.com", "alice", "uid-alice", null);
		ReflectionTestUtils.setField(viewer, "id", 10);
		AuthenticatedFirebaseUser firebaseUser = new AuthenticatedFirebaseUser("uid-alice", "alice@example.com", "alice", null, true, "password");

		when(userRepository.findById(20)).thenReturn(Optional.of(target));
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(viewer);
		when(followRepository.existsByIdFollowerIdAndIdFolloweeId(10, 20)).thenReturn(true);
		when(followRepository.countByIdFollowerId(20)).thenReturn(3L);
		when(followRepository.countByIdFolloweeId(20)).thenReturn(12L);

		UserProfileDTO dto = userProfileService.getProfile(20, firebaseUser);

		assertThat(dto.followingCount()).isEqualTo(3);
		assertThat(dto.followersCount()).isEqualTo(12);
		assertThat(dto.following()).isTrue();
	}

	@Test
	void getProfile_exposesAdminFlagOfTheTargetUser() {
		User adminTarget = new User("root@example.com", "root", "uid-root", null);
		ReflectionTestUtils.setField(adminTarget, "id", 1);
		ReflectionTestUtils.setField(adminTarget, "admin", true);
		User normalTarget = new User("bob@example.com", "bob", "uid-bob", null);
		ReflectionTestUtils.setField(normalTarget, "id", 2);
		when(userRepository.findById(1)).thenReturn(Optional.of(adminTarget));
		when(userRepository.findById(2)).thenReturn(Optional.of(normalTarget));

		assertThat(userProfileService.getProfile(1).admin()).isTrue();
		assertThat(userProfileService.getProfile(2).admin()).isFalse();
	}

	@Test
	void getFollowedUsers_queriesViewerFollowsWithSidebarLimit() {
		User viewer = new User("alice@example.com", "alice", "uid-alice", null);
		ReflectionTestUtils.setField(viewer, "id", 10);
		AuthenticatedFirebaseUser firebaseUser = new AuthenticatedFirebaseUser("uid-alice", "alice@example.com", "alice", null, true, "password");
		List<UserSearchResultDTO> followed = List.of(new UserSearchResultDTO(20, "bob", null));
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(viewer);
		when(followRepository.findFollowedUsers(10, PageRequest.of(0, 20))).thenReturn(followed);

		assertThat(userProfileService.getFollowedUsers(firebaseUser)).isEqualTo(followed);
	}

	@Test
	void followUser_throwsCannotFollowSelf_whenTargetingSelf() {
		User self = new User("alice@example.com", "alice", "uid-alice", null);
		ReflectionTestUtils.setField(self, "id", 10);
		AuthenticatedFirebaseUser firebaseUser = new AuthenticatedFirebaseUser("uid-alice", "alice@example.com", "alice", null, true, "password");

		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(self);
		when(userRepository.existsById(10)).thenReturn(true);

		assertThatThrownBy(() -> userProfileService.followUser(10, firebaseUser))
				.isInstanceOf(ApiException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.CANNOT_FOLLOW_SELF);
	}

	@Test
	void followUser_throwsProfileNotFound_whenTargetMissing() {
		User viewer = new User("alice@example.com", "alice", "uid-alice", null);
		ReflectionTestUtils.setField(viewer, "id", 10);
		AuthenticatedFirebaseUser firebaseUser = new AuthenticatedFirebaseUser("uid-alice", "alice@example.com", "alice", null, true, "password");

		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(viewer);
		when(userRepository.existsById(99)).thenReturn(false);

		assertThatThrownBy(() -> userProfileService.followUser(99, firebaseUser))
				.isInstanceOf(ApiException.class)
				.extracting("errorCode")
				.isEqualTo(ErrorCode.PROFILE_NOT_FOUND);
	}

	@Test
	void followUser_insertsAndReturnsUpdatedCounts() {
		User viewer = new User("alice@example.com", "alice", "uid-alice", null);
		ReflectionTestUtils.setField(viewer, "id", 10);
		AuthenticatedFirebaseUser firebaseUser = new AuthenticatedFirebaseUser("uid-alice", "alice@example.com", "alice", null, true, "password");

		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(viewer);
		when(userRepository.existsById(20)).thenReturn(true);
		when(followRepository.countByIdFollowerId(20)).thenReturn(4L);
		when(followRepository.countByIdFolloweeId(20)).thenReturn(8L);

		FollowStatusDTO status = userProfileService.followUser(20, firebaseUser);

		verify(followRepository).followUser(10, 20);
		assertThat(status.following()).isTrue();
		assertThat(status.followingCount()).isEqualTo(4);
		assertThat(status.followersCount()).isEqualTo(8);
	}

	@Test
	void followUser_notifiesOnlyWhenARowWasActuallyInserted() {
		User viewer = new User("alice@example.com", "alice", "uid-alice", null);
		ReflectionTestUtils.setField(viewer, "id", 10);
		AuthenticatedFirebaseUser firebaseUser = new AuthenticatedFirebaseUser("uid-alice", "alice@example.com", "alice", null, true, "password");
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(viewer);
		when(userRepository.existsById(20)).thenReturn(true);
		when(followRepository.followUser(10, 20)).thenReturn(1, 0, 0);

		userProfileService.followUser(20, firebaseUser);
		userProfileService.followUser(20, firebaseUser);
		userProfileService.followUser(20, firebaseUser);

		verify(notificationPublisher, org.mockito.Mockito.times(1)).publish(org.mockito.ArgumentMatchers.any());
	}

	@Test
	void unfollowUser_deletesAndReturnsUpdatedCounts() {
		User viewer = new User("alice@example.com", "alice", "uid-alice", null);
		ReflectionTestUtils.setField(viewer, "id", 10);
		AuthenticatedFirebaseUser firebaseUser = new AuthenticatedFirebaseUser("uid-alice", "alice@example.com", "alice", null, true, "password");

		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(viewer);
		when(userRepository.existsById(20)).thenReturn(true);
		when(followRepository.countByIdFollowerId(20)).thenReturn(4L);
		when(followRepository.countByIdFolloweeId(20)).thenReturn(7L);

		FollowStatusDTO status = userProfileService.unfollowUser(20, firebaseUser);

		verify(followRepository).deleteByIdFollowerIdAndIdFolloweeId(10, 20);
		assertThat(status.following()).isFalse();
		assertThat(status.followingCount()).isEqualTo(4);
		assertThat(status.followersCount()).isEqualTo(7);
	}
}
