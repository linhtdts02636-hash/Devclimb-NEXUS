package com.devclimb.user;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.admin.AdminWarnDTO;
import com.devclimb.admin.SessionRevocationService;
import com.devclimb.admin.SystemWarnRepository;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.moderation.CommunityWarnRepository;
import com.google.firebase.auth.AuthErrorCode;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.UserRecord;

// Xử lý phần cài đặt tài khoản của chính người dùng: xem cảnh cáo, đổi email (đồng bộ Firebase) và tự vô hiệu hoá tài khoản.
@Service
public class UserSettingsService {

	private static final int MAXIMUM_EMAIL_LENGTH = 50;
	private static final Comparator<UserWarnDTO> NEWEST_FIRST = Comparator
			.comparing(UserWarnDTO::issuedAt, Comparator.nullsLast(Comparator.reverseOrder()))
			.thenComparing(UserWarnDTO::id, Comparator.nullsLast(Comparator.reverseOrder()));

	private final AuthenticationService authenticationService;
	private final UserRepository userRepository;
	private final UserCommunityRepository userCommunityRepository;
	private final SystemWarnRepository systemWarnRepository;
	private final CommunityWarnRepository communityWarnRepository;
	private final SessionRevocationService sessionRevocationService;
	private final ObjectProvider<FirebaseAuth> firebaseAuthProvider;
	private final Clock clock;

	@Autowired
	public UserSettingsService(
			AuthenticationService authenticationService,
			UserRepository userRepository,
			UserCommunityRepository userCommunityRepository,
			SystemWarnRepository systemWarnRepository,
			CommunityWarnRepository communityWarnRepository,
			SessionRevocationService sessionRevocationService,
			ObjectProvider<FirebaseAuth> firebaseAuthProvider) {
		this(authenticationService, userRepository, userCommunityRepository, systemWarnRepository,
				communityWarnRepository, sessionRevocationService, firebaseAuthProvider, Clock.systemUTC());
	}

	// Cho phép test truyền Clock cố định để kiểm tra cảnh cáo còn hạn và hết hạn.
	UserSettingsService(
			AuthenticationService authenticationService,
			UserRepository userRepository,
			UserCommunityRepository userCommunityRepository,
			SystemWarnRepository systemWarnRepository,
			CommunityWarnRepository communityWarnRepository,
			SessionRevocationService sessionRevocationService,
			ObjectProvider<FirebaseAuth> firebaseAuthProvider,
			Clock clock) {
		this.authenticationService = authenticationService;
		this.userRepository = userRepository;
		this.userCommunityRepository = userCommunityRepository;
		this.systemWarnRepository = systemWarnRepository;
		this.communityWarnRepository = communityWarnRepository;
		this.sessionRevocationService = sessionRevocationService;
		this.firebaseAuthProvider = firebaseAuthProvider;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<UserWarnDTO> getMyWarnings(AuthenticatedFirebaseUser firebaseUser) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Instant now = clock.instant();

		List<UserWarnDTO> combined = new ArrayList<>();
		for (AdminWarnDTO systemWarn : systemWarnRepository.findHistoryOfUser(user.getId(), now)) {
			combined.add(new UserWarnDTO(
					systemWarn.id(),
					systemWarn.reason(),
					"Platform",
					systemWarn.warnerName(),
					"System",
					systemWarn.startDate(),
					systemWarn.endDate(),
					systemWarn.active()));
		}
		combined.addAll(communityWarnRepository.findHistoryOfUser(user.getId(), now));
		combined.sort(NEWEST_FIRST);
		return combined;
	}

	@Transactional
	public UserDTO updateMyEmail(AuthenticatedFirebaseUser firebaseUser, UpdateEmailRequest request) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		String normalizedEmail = request.email() == null ? "" : request.email().trim().toLowerCase(Locale.ROOT);
		if (normalizedEmail.isEmpty() || normalizedEmail.length() > MAXIMUM_EMAIL_LENGTH) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
		if (normalizedEmail.equalsIgnoreCase(user.getEmail())) {
			return UserDTO.from(user);
		}
		if (userRepository.existsByEmailIgnoreCaseAndIdNot(normalizedEmail, user.getId())) {
			throw new ApiException(ErrorCode.EMAIL_IN_USE);
		}

		// Ghi và flush DB trước khi gọi Firebase: nếu DB lỗi thì không chạm Firebase, còn Firebase lỗi thì transaction tự rollback.
		user.setEmail(normalizedEmail);
		User savedUser = userRepository.saveAndFlush(user);
		syncFirebaseEmail(savedUser.getFirebaseUid(), normalizedEmail);
		return UserDTO.from(savedUser);
	}

	@Transactional
	public void deactivateMyAccount(AuthenticatedFirebaseUser firebaseUser) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		if (userCommunityRepository.existsByIdUserIdAndOwnerTrueAndMemberTrue(user.getId())) {
			throw new ApiException(ErrorCode.CANNOT_DEACTIVATE_COMMUNITY_OWNER);
		}
		user.deactivate();
		userRepository.save(user);
		sessionRevocationService.revokeAfterCommit(user.getFirebaseUid());
	}

	private void syncFirebaseEmail(String firebaseUid, String normalizedEmail) {
		FirebaseAuth firebaseAuth = firebaseAuthProvider.getIfAvailable();
		if (firebaseAuth == null) {
			throw new ApiException(ErrorCode.INTERNAL_ERROR);
		}
		try {
			firebaseAuth.updateUser(new UserRecord.UpdateRequest(firebaseUid).setEmail(normalizedEmail));
		} catch (FirebaseAuthException exception) {
			if (exception.getAuthErrorCode() == AuthErrorCode.EMAIL_ALREADY_EXISTS) {
				throw new ApiException(ErrorCode.EMAIL_IN_USE);
			}
			throw new ApiException(ErrorCode.INTERNAL_ERROR);
		}
	}
}
