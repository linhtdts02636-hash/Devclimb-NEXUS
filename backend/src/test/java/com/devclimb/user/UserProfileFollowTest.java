package com.devclimb.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
// Lớp này kiểm thử các kịch bản của người dùng hồ sơ theo dõi bằng JUnit 5 và Mockito.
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

	// Tình huống: lấy hồ sơ trả về thực tế theo dõi counts và người xem đang theo dõi state. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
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

	// Tình huống: theo dõi người dùng ném không thể theo dõi chính mình bản thân khi nhắm đến bản thân. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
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

	// Tình huống: theo dõi người dùng ném lỗi hồ sơ không found khi đối tượng không tồn tại. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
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

	// Tình huống: theo dõi người dùng chèn và trả về updated counts. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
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

	// Tình huống: theo dõi người dùng thông báo chỉ khi arow đã thực sự được chèn. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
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

	// Tình huống: bỏ theo dõi người dùng xoá và trả về updated counts. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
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
