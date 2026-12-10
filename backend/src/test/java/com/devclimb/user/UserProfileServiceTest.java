package com.devclimb.user;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.achievement.AchievementRepository;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.contest.ContestRepository;
import com.devclimb.contest.ContestService;
import com.devclimb.contest.UserContestRepository;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.puzzle.PuzzleService;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.upload.ImageUploadService;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của người dùng hồ sơ dịch vụ bằng JUnit 5 và Mockito.
class UserProfileServiceTest {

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

	@InjectMocks
	private UserProfileService userProfileService;

	// Tình huống: lấy hồ sơ trả về hồ sơ hoặc ném lỗi hồ sơ không found. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void getProfile_returnsProfileOrThrowsProfileNotFound() {
		User target = user(8);
		when(userRepository.findById(8)).thenReturn(Optional.of(target));

		UserProfileDTO dto = userProfileService.getProfile(8);
		assertThat(dto.id()).isEqualTo(8);
		assertThat(dto.name()).isEqualTo("user8");

		when(userRepository.findById(99)).thenReturn(Optional.empty());
		assertErrorCode(() -> userProfileService.getProfile(99), ErrorCode.PROFILE_NOT_FOUND);
	}

	// Tình huống: cập nhật my hồ sơ từ chối rỗng tên và keeps unchanged bên ngoài ảnh đại diện. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void updateMyProfile_rejectsBlankNameAndKeepsUnchangedExternalAvatar() {
		User current = user(8);
		current.setImageUrl("https://lh3.googleusercontent.com/old-avatar");
		when(authenticationService.findCurrentUser(any())).thenReturn(current);

		assertErrorCode(
				() -> userProfileService.updateMyProfile(firebaseUser(), new UpdateProfileRequest("   ", "bio", null, null)),
				ErrorCode.INVALID_REQUEST);

		when(userRepository.saveAndFlush(current)).thenReturn(current);
		when(imageUploadService.requireOwnedUrl("https://cdn.example.com/users/banners/8/b.png", "users/banners/8/"))
				.thenReturn("https://cdn.example.com/users/banners/8/b.png");

		UserProfileDTO updated = userProfileService.updateMyProfile(firebaseUser(), new UpdateProfileRequest(
				"  New Name ",
				"Hello",
				"https://lh3.googleusercontent.com/old-avatar",
				"https://cdn.example.com/users/banners/8/b.png"));

		assertThat(updated.name()).isEqualTo("New Name");
		assertThat(updated.bio()).isEqualTo("Hello");
		assertThat(updated.imageUrl()).isEqualTo("https://lh3.googleusercontent.com/old-avatar");
		assertThat(updated.bannerUrl()).isEqualTo("https://cdn.example.com/users/banners/8/b.png");
		// Ảnh Google cũ không đổi thì không kiểm tra prefix R2.
		verify(imageUploadService, never()).requireOwnedUrl("https://lh3.googleusercontent.com/old-avatar",
				"users/avatars/8/");
	}
}
