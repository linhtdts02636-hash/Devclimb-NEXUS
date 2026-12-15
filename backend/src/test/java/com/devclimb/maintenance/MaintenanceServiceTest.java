package com.devclimb.maintenance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.support.TestData;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

@Tag("unit")
class MaintenanceServiceTest {

	private static final long ONE_SECOND = 1_000_000_000L;

	private MaintenanceRepository maintenanceRepository;
	private UserRepository userRepository;
	private AuthenticationService authenticationService;
	private AtomicLong clock;
	private MaintenanceService service;
	private AuthenticatedFirebaseUser firebaseUser;

	@BeforeEach
	void setUp() {
		maintenanceRepository = mock(MaintenanceRepository.class);
		userRepository = mock(UserRepository.class);
		authenticationService = mock(AuthenticationService.class);
		clock = new AtomicLong(10 * ONE_SECOND);
		service = new MaintenanceService(maintenanceRepository, userRepository, authenticationService, clock::get);
		firebaseUser = TestData.firebaseUser();
	}

	private MaintenanceSetting setting(boolean enabled) {
		MaintenanceSetting setting = new MaintenanceSetting(MaintenanceSetting.SINGLE_ROW_ID);
		setting.change(enabled);
		return setting;
	}

	@Test
	void isEnabled_readsTheSingleRowAndCachesItForAFewSeconds() {
		when(maintenanceRepository.findById(MaintenanceSetting.SINGLE_ROW_ID)).thenReturn(Optional.of(setting(true)));

		assertThat(service.isEnabled()).isTrue();
		clock.addAndGet(2 * ONE_SECOND);
		assertThat(service.isEnabled()).isTrue();
		verify(maintenanceRepository, times(1)).findById(MaintenanceSetting.SINGLE_ROW_ID);

		clock.addAndGet(2 * ONE_SECOND);
		assertThat(service.isEnabled()).isTrue();
		verify(maintenanceRepository, times(2)).findById(MaintenanceSetting.SINGLE_ROW_ID);
	}

	@Test
	void isEnabled_isOffWhenRowIsMissing() {
		when(maintenanceRepository.findById(MaintenanceSetting.SINGLE_ROW_ID)).thenReturn(Optional.empty());

		assertThat(service.isEnabled()).isFalse();
	}

	@Test
	void isEnabled_failsOpenWhenDatabaseThrows() {
		when(maintenanceRepository.findById(MaintenanceSetting.SINGLE_ROW_ID))
				.thenThrow(new IllegalStateException("relation maintenance does not exist"));

		assertThat(service.isEnabled()).isFalse();
	}

	@Test
	void blocks_isFalseWithoutTouchingUsersWhenMaintenanceIsOff() {
		when(maintenanceRepository.findById(MaintenanceSetting.SINGLE_ROW_ID)).thenReturn(Optional.of(setting(false)));

		assertThat(service.blocks(firebaseUser)).isFalse();
		verify(userRepository, never()).findByFirebaseUid(any());
	}

	@Test
	void blocks_letsAdminsThroughAndStopsOthersWhileMaintenanceIsOn() {
		when(maintenanceRepository.findById(MaintenanceSetting.SINGLE_ROW_ID)).thenReturn(Optional.of(setting(true)));
		User admin = mock(User.class);
		when(admin.isAdmin()).thenReturn(true);
		User member = mock(User.class);
		when(member.isAdmin()).thenReturn(false);

		when(userRepository.findByFirebaseUid(firebaseUser.firebaseUid())).thenReturn(Optional.of(admin));
		assertThat(service.blocks(firebaseUser)).isFalse();

		when(userRepository.findByFirebaseUid(firebaseUser.firebaseUid())).thenReturn(Optional.of(member));
		assertThat(service.blocks(firebaseUser)).isTrue();

		when(userRepository.findByFirebaseUid(firebaseUser.firebaseUid())).thenReturn(Optional.empty());
		assertThat(service.blocks(firebaseUser)).isTrue();
	}

	@Test
	void setEnabled_requiresAdminAndDoesNotSaveWhenDenied() {
		when(authenticationService.findCurrentAdmin(firebaseUser)).thenThrow(new ApiException(ErrorCode.ADMIN_REQUIRED));

		assertThatThrownBy(() -> service.setEnabled(firebaseUser, true))
				.isInstanceOfSatisfying(ApiException.class,
						exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.ADMIN_REQUIRED));
		verify(maintenanceRepository, never()).save(any());
	}

	@Test
	void setEnabled_rejectsMissingValue() {
		when(authenticationService.findCurrentAdmin(firebaseUser)).thenReturn(TestData.user(1));

		assertThatThrownBy(() -> service.setEnabled(firebaseUser, null))
				.isInstanceOfSatisfying(ApiException.class,
						exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.INVALID_REQUEST));
	}

	@Test
	void setEnabled_savesTheRowAndDropsTheCache() {
		MaintenanceSetting row = setting(false);
		when(maintenanceRepository.findById(MaintenanceSetting.SINGLE_ROW_ID)).thenReturn(Optional.of(row));
		when(authenticationService.findCurrentAdmin(firebaseUser)).thenReturn(TestData.user(1));
		assertThat(service.isEnabled()).isFalse();

		MaintenanceDTO result = service.setEnabled(firebaseUser, true);

		assertThat(result.enabled()).isTrue();
		assertThat(row.isEnabled()).isTrue();
		verify(maintenanceRepository).save(row);
		assertThat(service.isEnabled()).isTrue();
	}
}
