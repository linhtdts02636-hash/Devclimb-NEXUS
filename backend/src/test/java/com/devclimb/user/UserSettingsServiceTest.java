package com.devclimb.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import com.devclimb.admin.AdminWarnDTO;
import com.devclimb.admin.SessionRevocationService;
import com.devclimb.admin.SystemWarnRepository;
import com.devclimb.admin.ViolationType;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.moderation.CommunityWarnRepository;
import com.devclimb.support.TestData;
import com.google.firebase.auth.AuthErrorCode;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.UserRecord;

// Kiểm thử nghiệp vụ cài đặt tài khoản: lấy cảnh cáo, đổi email và tự vô hiệu hoá tài khoản.
@ExtendWith(MockitoExtension.class)
class UserSettingsServiceTest {

	private static final Instant NOW = Instant.parse("2026-12-13T00:00:00Z");

	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private UserRepository userRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private SystemWarnRepository systemWarnRepository;
	@Mock
	private CommunityWarnRepository communityWarnRepository;
	@Mock
	private SessionRevocationService sessionRevocationService;
	@Mock
	private ObjectProvider<FirebaseAuth> firebaseAuthProvider;
	@Mock
	private FirebaseAuth firebaseAuth;

	private UserSettingsService service;
	private AuthenticatedFirebaseUser firebaseUser;
	private User currentUser;

	@BeforeEach
	void setUp() {
		service = new UserSettingsService(
				authenticationService,
				userRepository,
				userCommunityRepository,
				systemWarnRepository,
				communityWarnRepository,
				sessionRevocationService,
				firebaseAuthProvider,
				Clock.fixed(NOW, ZoneOffset.UTC));
		firebaseUser = TestData.firebaseUser();
		currentUser = TestData.user(7);
		currentUser.setBio("Original bio");
		currentUser.setImageUrl("https://cdn.example/avatar.png");
		currentUser.setBannerUrl("https://cdn.example/banner.png");
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(currentUser);
		lenient().when(firebaseAuthProvider.getIfAvailable()).thenReturn(firebaseAuth);
	}

	@Test
	void getMyWarnings_mergesSystemAndCommunityWarnsNewestFirst() {
		// Gộp cảnh cáo hệ thống và cộng đồng, sắp xếp bản ghi mới nhất lên đầu.
		Instant earlier = NOW.minusSeconds(7200);
		Instant later = NOW.minusSeconds(3600);
		AdminWarnDTO systemWarn = new AdminWarnDTO(
				10, ViolationType.SPAM, "Spamming links", true, earlier, NOW.plusSeconds(86400), "admin_one");
		UserWarnDTO communityWarn = new UserWarnDTO(
				22, "Off-topic post", "c/algorithms", "mod_linh", "Community", later, NOW.minusSeconds(60), false);

		when(systemWarnRepository.findHistoryOfUser(7, NOW)).thenReturn(List.of(systemWarn));
		when(communityWarnRepository.findHistoryOfUser(7, NOW)).thenReturn(List.of(communityWarn));

		List<UserWarnDTO> result = service.getMyWarnings(firebaseUser);

		assertThat(result).hasSize(2);
		assertThat(result.get(0).source()).isEqualTo("c/algorithms");
		assertThat(result.get(0).active()).isFalse();
		assertThat(result.get(1).source()).isEqualTo("Platform");
		assertThat(result.get(1).type()).isEqualTo("System");
		assertThat(result.get(1).active()).isTrue();
	}

	@Test
	void updateMyEmail_syncsFirebaseAndDatabase() throws Exception {
		// Đổi email hợp lệ: chuẩn hoá chữ thường, flush DB và đồng bộ Firebase Auth.
		when(userRepository.existsByEmailIgnoreCaseAndIdNot("new@example.com", 7)).thenReturn(false);
		when(userRepository.saveAndFlush(currentUser)).thenReturn(currentUser);

		UserDTO updated = service.updateMyEmail(firebaseUser, new UpdateEmailRequest("  New@Example.com "));

		assertThat(updated.email()).isEqualTo("new@example.com");
		verify(userRepository).saveAndFlush(currentUser);
		verify(firebaseAuth).updateUser(any(UserRecord.UpdateRequest.class));
	}

	@Test
	void updateMyEmail_throwsInternalErrorWhenFirebaseUnavailable() {
		// Không cho đổi email âm thầm khi FirebaseAuth chưa khả dụng.
		when(userRepository.existsByEmailIgnoreCaseAndIdNot("new@example.com", 7)).thenReturn(false);
		when(userRepository.saveAndFlush(currentUser)).thenReturn(currentUser);
		when(firebaseAuthProvider.getIfAvailable()).thenReturn(null);

		TestData.assertErrorCode(
				() -> service.updateMyEmail(firebaseUser, new UpdateEmailRequest("new@example.com")),
				ErrorCode.INTERNAL_ERROR);
	}

	@Test
	void updateMyEmail_mapsFirebaseDuplicateEmailToEmailInUse() throws Exception {
		// Nếu Firebase báo email đã tồn tại thì trả EMAIL_IN_USE để rollback transaction.
		when(userRepository.existsByEmailIgnoreCaseAndIdNot("new@example.com", 7)).thenReturn(false);
		when(userRepository.saveAndFlush(currentUser)).thenReturn(currentUser);
		FirebaseAuthException duplicateException = mock(FirebaseAuthException.class);
		when(duplicateException.getAuthErrorCode()).thenReturn(AuthErrorCode.EMAIL_ALREADY_EXISTS);
		doThrow(duplicateException).when(firebaseAuth).updateUser(any(UserRecord.UpdateRequest.class));

		TestData.assertErrorCode(
				() -> service.updateMyEmail(firebaseUser, new UpdateEmailRequest("new@example.com")),
				ErrorCode.EMAIL_IN_USE);
	}

	@Test
	void updateMyEmail_rejectsDuplicateEmail() throws Exception {
		// Từ chối nếu email đã được tài khoản khác sử dụng.
		when(userRepository.existsByEmailIgnoreCaseAndIdNot("taken@example.com", 7)).thenReturn(true);

		TestData.assertErrorCode(
				() -> service.updateMyEmail(firebaseUser, new UpdateEmailRequest("taken@example.com")),
				ErrorCode.EMAIL_IN_USE);

		verify(firebaseAuth, never()).updateUser(any());
		verify(userRepository, never()).save(any());
	}

	@Test
	void deactivateMyAccount_blocksCommunityOwner() {
		// Không cho tự vô hiệu hoá nếu người dùng vẫn đang là chủ cộng đồng.
		when(userCommunityRepository.existsByIdUserIdAndOwnerTrueAndMemberTrue(7)).thenReturn(true);

		TestData.assertErrorCode(
				() -> service.deactivateMyAccount(firebaseUser),
				ErrorCode.CANNOT_DEACTIVATE_COMMUNITY_OWNER);

		assertThat(currentUser.isActive()).isTrue();
		verify(userRepository, never()).save(any());
		verify(sessionRevocationService, never()).revokeAfterCommit(any());
	}

	@Test
	void deactivateMyAccount_deactivatesClearsProfileAndRevokesSession() {
		// Vô hiệu hoá tài khoản, xoá thông tin hồ sơ công khai và thu hồi phiên Firebase.
		when(userCommunityRepository.existsByIdUserIdAndOwnerTrueAndMemberTrue(7)).thenReturn(false);

		service.deactivateMyAccount(firebaseUser);

		assertThat(currentUser.isActive()).isFalse();
		assertThat(currentUser.getBio()).isNull();
		assertThat(currentUser.getImageUrl()).isNull();
		assertThat(currentUser.getBannerUrl()).isNull();
		verify(userRepository).save(currentUser);
		verify(sessionRevocationService).revokeAfterCommit(currentUser.getFirebaseUid());
	}
}
