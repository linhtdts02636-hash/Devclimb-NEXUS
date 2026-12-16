package com.devclimb.maintenance;

import java.util.function.LongSupplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

@Service
public class MaintenanceService {

	private static final Logger LOGGER = LoggerFactory.getLogger(MaintenanceService.class);
	// Mỗi backend blue/green giữ cache riêng nên chỉ cache vài giây để bật/tắt có hiệu lực gần như ngay.
	private static final long CACHE_TIME_TO_LIVE_NANOS = 3_000_000_000L;

	private record CachedState(boolean enabled, long loadedAtNanos) {
	}

	private final MaintenanceRepository maintenanceRepository;
	private final UserRepository userRepository;
	private final AuthenticationService authenticationService;
	private final LongSupplier nanoClock;
	private volatile CachedState cachedState;

	@Autowired
	public MaintenanceService(MaintenanceRepository maintenanceRepository, UserRepository userRepository,
			AuthenticationService authenticationService) {
		this(maintenanceRepository, userRepository, authenticationService, System::nanoTime);
	}

	MaintenanceService(MaintenanceRepository maintenanceRepository, UserRepository userRepository,
			AuthenticationService authenticationService, LongSupplier nanoClock) {
		this.maintenanceRepository = maintenanceRepository;
		this.userRepository = userRepository;
		this.authenticationService = authenticationService;
		this.nanoClock = nanoClock;
	}

	public boolean isEnabled() {
		CachedState state = cachedState;
		long now = nanoClock.getAsLong();
		if (state != null && now - state.loadedAtNanos() < CACHE_TIME_TO_LIVE_NANOS) {
			return state.enabled();
		}
		boolean enabled = loadEnabled();
		cachedState = new CachedState(enabled, now);
		return enabled;
	}

	// Lỗi DB hoặc bảng chưa tạo thì coi như tắt: công tắc hỏng không được tự làm sập cả hệ thống.
	private boolean loadEnabled() {
		try {
			return maintenanceRepository.findById(MaintenanceSetting.SINGLE_ROW_ID)
					.map(MaintenanceSetting::isEnabled)
					.orElse(false);
		} catch (RuntimeException exception) {
			LOGGER.warn("Could not read maintenance state, treating it as off: {}", exception.getMessage());
			return false;
		}
	}

	// Chỉ tra người dùng khi đang bảo trì; người chưa có tài khoản (đang đăng ký) cũng bị chặn như người thường.
	public boolean blocks(AuthenticatedFirebaseUser firebaseUser) {
		if (!isEnabled()) {
			return false;
		}
		try {
			return userRepository.findByFirebaseUid(firebaseUser.firebaseUid())
					.map(user -> !user.isAdmin())
					.orElse(true);
		} catch (RuntimeException exception) {
			LOGGER.warn("Could not check admin status during maintenance, letting the request through: {}",
					exception.getMessage());
			return false;
		}
	}

	// Ghi giá trị mới vào cache sau khi commit: xoá cache trước commit thì request khác chen vào sẽ đọc lại dòng cũ và cache sai thêm vài giây.
	private void publishAfterCommit(boolean enabled) {
		if (!TransactionSynchronizationManager.isSynchronizationActive()) {
			cachedState = new CachedState(enabled, nanoClock.getAsLong());
			return;
		}
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				cachedState = new CachedState(enabled, nanoClock.getAsLong());
			}
		});
	}

	@Transactional
	public MaintenanceDTO setEnabled(AuthenticatedFirebaseUser firebaseUser, Boolean enabled) {
		authenticationService.findCurrentAdmin(firebaseUser);
		if (enabled == null) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
		MaintenanceSetting setting = maintenanceRepository.findById(MaintenanceSetting.SINGLE_ROW_ID)
				.orElseGet(() -> new MaintenanceSetting(MaintenanceSetting.SINGLE_ROW_ID));
		setting.change(enabled);
		maintenanceRepository.save(setting);
		publishAfterCommit(enabled);
		return new MaintenanceDTO(enabled);
	}
}
