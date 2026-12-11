package com.devclimb.auth;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;
import com.devclimb.admin.SystemWarnRepository;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
class AuthenticationServiceTest {

	@Mock
	private UserRepository userRepository;
	@Mock
	private SystemWarnRepository systemWarnRepository;

	@InjectMocks
	private AuthenticationService authenticationService;

	private AuthenticatedFirebaseUser firebaseUser(String email, String displayName, String pictureUrl,
			boolean emailVerified, String provider) {
		return new AuthenticatedFirebaseUser("uid-1", email, displayName, pictureUrl, emailVerified, provider);
	}

	@Test
	void signIn_returnsExistingActiveUserWithoutRegistering() {
		User existing = user(7);
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.of(existing));

		User result = authenticationService.signIn(firebaseUser("u@example.com", "Climber", null, true, "password"));

		assertThat(result).isSameAs(existing);
		verify(userRepository, never()).save(any());
	}

	@Test
	void signIn_rejectsUnverifiedPasswordAccount() {
		assertErrorCode(
				() -> authenticationService.signIn(firebaseUser("u@example.com", "Climber", null, false, "password")),
				ErrorCode.EMAIL_NOT_VERIFIED);
	}

	@Test
	void signIn_allowsUnverifiedOAuthAccount() {
		User existing = user(7);
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.of(existing));

		User result = authenticationService.signIn(firebaseUser("u@example.com", "Climber", null, false, "github.com"));

		assertThat(result).isSameAs(existing);
	}

	@Test
	void signIn_rejectsDisabledUser() {
		User disabled = user(7);
		ReflectionTestUtils.setField(disabled, "active", false);
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.of(disabled));

		assertErrorCode(
				() -> authenticationService.signIn(firebaseUser("u@example.com", "Climber", null, true, "password")),
				ErrorCode.ACCOUNT_DISABLED);
	}

	@Test
	void signIn_disabledUserSeesTheLatestBanReason() {
		User disabled = user(7);
		ReflectionTestUtils.setField(disabled, "active", false);
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.of(disabled));
		when(systemWarnRepository.latestActiveReasonOfUser(7)).thenReturn(Optional.of("Posting scams"));

		assertThatThrownBy(
				() -> authenticationService.signIn(firebaseUser("u@example.com", "Climber", null, true, "password")))
				.isInstanceOfSatisfying(ApiException.class, exception -> {
					assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.ACCOUNT_DISABLED);
					assertThat(exception.getMessage()).endsWith("Reason: Posting scams");
				});
	}

	@Test
	void findCurrentAdmin_rejectsRegularUsersAndAcceptsAdmins() {
		User regular = user(4);
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.of(regular));
		assertErrorCode(
				() -> authenticationService.findCurrentAdmin(firebaseUser("u@example.com", "U", null, true, "password")),
				ErrorCode.ADMIN_REQUIRED);

		ReflectionTestUtils.setField(regular, "admin", true);
		assertThat(authenticationService
				.findCurrentAdmin(firebaseUser("u@example.com", "U", null, true, "password"))).isSameAs(regular);
	}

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

	@Test
	void signIn_throwsAccountConflictWhenAllSuffixAttemptsAreTaken() {
		when(userRepository.findByFirebaseUid("uid-1")).thenReturn(Optional.empty());
		when(userRepository.existsByNameIgnoreCase(anyString())).thenReturn(true);

		assertErrorCode(
				() -> authenticationService.signIn(firebaseUser("a@example.com", "Alice", null, true, "google.com")),
				ErrorCode.ACCOUNT_CONFLICT);
	}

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
