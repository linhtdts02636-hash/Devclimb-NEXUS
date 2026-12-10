package com.devclimb.auth;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của xác thực dịch vụ bằng JUnit 5 và Mockito.
class AuthenticationServiceTest {

	@Mock
	private UserRepository userRepository;

	@InjectMocks
	private AuthenticationService authenticationService;

	private AuthenticatedFirebaseUser firebaseUser(String email, String displayName, String pictureUrl,
			boolean emailVerified, String provider) {
		return new AuthenticatedFirebaseUser("uid-1", email, displayName, pictureUrl, emailVerified, provider);
	}

	// Tình huống: sign trong trả về existing đang hoạt động người dùng không có registering. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void signIn_returnsExistingActiveUserWithoutRegistering() {
		User existing = user(7);
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.of(existing));

		User result = authenticationService.signIn(firebaseUser("u@example.com", "Climber", null, true, "password"));

		assertThat(result).isSameAs(existing);
		verify(userRepository, never()).save(any());
	}

	// Tình huống: sign trong từ chối unverified mật khẩu account. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void signIn_rejectsUnverifiedPasswordAccount() {
		assertErrorCode(
				() -> authenticationService.signIn(firebaseUser("u@example.com", "Climber", null, false, "password")),
				ErrorCode.EMAIL_NOT_VERIFIED);
	}

	// Tình huống: sign trong allows unverified oauth account. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void signIn_allowsUnverifiedOAuthAccount() {
		User existing = user(7);
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.of(existing));

		User result = authenticationService.signIn(firebaseUser("u@example.com", "Climber", null, false, "github.com"));

		assertThat(result).isSameAs(existing);
	}

	// Tình huống: sign trong từ chối disabled người dùng. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void signIn_rejectsDisabledUser() {
		User disabled = user(7);
		ReflectionTestUtils.setField(disabled, "active", false);
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.of(disabled));

		assertErrorCode(
				() -> authenticationService.signIn(firebaseUser("u@example.com", "Climber", null, true, "password")),
				ErrorCode.ACCOUNT_DISABLED);
	}

	// Tình huống: sign trong registers new người dùng có normalized email và https picture. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void signIn_registersNewUserWithNormalizedEmailAndHttpsPicture() {
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.empty());
		when(userRepository.existsByNameIgnoreCase("Nguyen   Van A".replaceAll("\\s+", " "))).thenReturn(false);
		when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

		User created = authenticationService.signIn(
				firebaseUser("  Alice@Example.COM ", "  Nguyen\u200B  Van   A ", "https://cdn.example.com/a.png", true,
						"google.com"));

		assertThat(created.getEmail()).isEqualTo("alice@example.com");
		assertThat(created.getName()).isEqualTo("Nguyen Van A");
		assertThat(created.getImageUrl()).isEqualTo("https://cdn.example.com/a.png");
	}

	// Tình huống: sign trong drops không https picture URL và falls back đến email local part. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void signIn_dropsNonHttpsPictureUrlAndFallsBackToEmailLocalPart() {
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.empty());
		when(userRepository.existsByNameIgnoreCase("bob")).thenReturn(false);
		when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

		User created = authenticationService.signIn(
				firebaseUser("bob@example.com", "   ", "http://insecure.example.com/a.png", true, "google.com"));

		assertThat(created.getName()).isEqualTo("bob");
		assertThat(created.getImageUrl()).isNull();
	}

	// Tình huống: sign trong từ chối thiếu hoặc too long email trên registration. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void signIn_rejectsMissingOrTooLongEmailOnRegistration() {
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.empty());

		assertErrorCode(
				() -> authenticationService.signIn(firebaseUser("   ", "Alice", null, true, "google.com")),
				ErrorCode.EMAIL_UNAVAILABLE);

		String longEmail = "a".repeat(45) + "@example.com";
		assertErrorCode(
				() -> authenticationService.signIn(firebaseUser(longEmail, "Alice", null, true, "google.com")),
				ErrorCode.EMAIL_TOO_LONG);
	}

	// Tình huống: sign trong appends suffix khi tên là reserved hoặc taken. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void signIn_appendsSuffixWhenNameIsReservedOrTaken() {
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.empty());
		// Tên "admin" nằm trong danh sách cấm; chỉ trả false cho tên có hậu tố.
		when(userRepository.existsByNameIgnoreCase(anyString())).thenAnswer(inv -> {
			String candidate = inv.getArgument(0);
			return !candidate.startsWith("admin-");
		});
		when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

		authenticationService.signIn(firebaseUser("a@example.com", "admin", null, true, "google.com"));

		ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
		verify(userRepository).save(captor.capture());
		assertThat(captor.getValue().getName()).matches("^admin-\\d{4}$");
	}

	// Tình huống: sign trong ném account conflict khi tất cả suffix attempts là taken. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void signIn_throwsAccountConflictWhenAllSuffixAttemptsAreTaken() {
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.empty());
		when(userRepository.existsByNameIgnoreCase(anyString())).thenReturn(true);

		assertErrorCode(
				() -> authenticationService.signIn(firebaseUser("a@example.com", "Alice", null, true, "google.com")),
				ErrorCode.ACCOUNT_CONFLICT);
	}

	// Tình huống: tìm hiện tại người dùng trả về đang hoạt động người dùng hoặc ném mong đợi errors. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void findCurrentUser_returnsActiveUserOrThrowsExpectedErrors() {
		User active = user(3);
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.of(active));
		assertThat(authenticationService.findCurrentUser(firebaseUser("u@example.com", "U", null, true, "password")))
				.isSameAs(active);

		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.empty());
		assertErrorCode(
				() -> authenticationService.findCurrentUser(firebaseUser("u@example.com", "U", null, true, "password")),
				ErrorCode.USER_NOT_FOUND);

		User disabled = user(4);
		ReflectionTestUtils.setField(disabled, "active", false);
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.of(disabled));
		assertErrorCode(
				() -> authenticationService.findCurrentUser(firebaseUser("u@example.com", "U", null, true, "password")),
				ErrorCode.ACCOUNT_DISABLED);
	}
}
