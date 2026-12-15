package com.devclimb.admin;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.CommunityService;
import com.devclimb.community.DeleteCommunityRequest;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

// Kiểm duyệt cấp nền tảng: cảnh cáo, khoá, gỡ khoá người dùng và cộng đồng, xoá cộng đồng.
// Mọi hàm bắt đầu bằng findCurrentAdmin nên người không phải quản trị viên bị chặn trước khi chạm tới dữ liệu.
@Service
public class AdminModerationService {

	// Cảnh cáo còn hiệu lực vượt số này thì khoá: ngưỡng 3 nghĩa là cảnh cáo thứ 4 bị khoá, giống quy tắc của cộng đồng.
	public static final int MAX_SYSTEM_WARNS = 3;

	private static final int DEFAULT_WARN_DURATION_DAYS = 90;
	private static final int MAXIMUM_WARN_DURATION_DAYS = 365;
	private static final int MAXIMUM_REASON_LENGTH = 1000;
	// Dòng ghi lý do khoá phải còn "hiệu lực" cho tới khi gỡ khoá, nên cho hạn rất xa.
	private static final int BAN_RECORD_DAYS = 36_500;
	private static final int MAXIMUM_PAGE_SIZE = 100;
	private static final Set<String> STATUS_FILTERS = Set.of("all", "active", "banned");

	private final AuthenticationService authenticationService;
	private final UserRepository userRepository;
	private final CommunityRepository communityRepository;
	private final UserCommunityRepository userCommunityRepository;
	private final SystemWarnRepository systemWarnRepository;
	private final AdminListRepository adminListRepository;
	private final CommunityService communityService;
	private final SessionRevocationService sessionRevocationService;
	private final Clock clock;

	@Autowired
	public AdminModerationService(AuthenticationService authenticationService, UserRepository userRepository,
			CommunityRepository communityRepository, UserCommunityRepository userCommunityRepository,
			SystemWarnRepository systemWarnRepository, AdminListRepository adminListRepository,
			CommunityService communityService, SessionRevocationService sessionRevocationService) {
		this(authenticationService, userRepository, communityRepository, userCommunityRepository, systemWarnRepository,
				adminListRepository, communityService, sessionRevocationService, Clock.systemUTC());
	}

	// Cho phép test cố định thời gian để kiểm tra ngày hết hạn.
	AdminModerationService(AuthenticationService authenticationService, UserRepository userRepository,
			CommunityRepository communityRepository, UserCommunityRepository userCommunityRepository,
			SystemWarnRepository systemWarnRepository, AdminListRepository adminListRepository,
			CommunityService communityService, SessionRevocationService sessionRevocationService, Clock clock) {
		this.authenticationService = authenticationService;
		this.userRepository = userRepository;
		this.communityRepository = communityRepository;
		this.userCommunityRepository = userCommunityRepository;
		this.systemWarnRepository = systemWarnRepository;
		this.adminListRepository = adminListRepository;
		this.communityService = communityService;
		this.sessionRevocationService = sessionRevocationService;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public AdminPageDTO<AdminUserDTO> listUsers(AuthenticatedFirebaseUser firebaseUser, String query, String status,
			int page, int size) {
		authenticationService.findCurrentAdmin(firebaseUser);
		return AdminPageDTO.of(adminListRepository.searchUsers(toPattern(query), requireStatus(status), clock.instant(),
				toPageRequest(page, size)));
	}

	@Transactional(readOnly = true)
	public AdminPageDTO<AdminCommunityDTO> listCommunities(AuthenticatedFirebaseUser firebaseUser, String query,
			String status, int page, int size) {
		authenticationService.findCurrentAdmin(firebaseUser);
		return AdminPageDTO.of(adminListRepository.searchCommunities(toPattern(query), requireStatus(status),
				clock.instant(), toPageRequest(page, size)));
	}

	@Transactional(readOnly = true)
	public List<AdminWarnDTO> listUserWarnings(AuthenticatedFirebaseUser firebaseUser, Integer userId) {
		authenticationService.findCurrentAdmin(firebaseUser);
		userRepository.findById(userId).orElseThrow(() -> new ApiException(ErrorCode.PROFILE_NOT_FOUND));
		return systemWarnRepository.findHistoryOfUser(userId, clock.instant());
	}

	@Transactional(readOnly = true)
	public List<AdminWarnDTO> listCommunityWarnings(AuthenticatedFirebaseUser firebaseUser, Integer communityId) {
		authenticationService.findCurrentAdmin(firebaseUser);
		requireCommunity(communityId);
		return systemWarnRepository.findHistoryOfCommunity(communityId, clock.instant());
	}

	@Transactional
	public AdminWarnResultDTO warnUser(AuthenticatedFirebaseUser firebaseUser, Integer userId, AdminWarnRequest request) {
		User admin = authenticationService.findCurrentAdmin(firebaseUser);
		User target = requireModeratableUser(admin, userId);
		if (!target.isActive()) {
			throw new ApiException(ErrorCode.TARGET_ALREADY_BANNED);
		}
		Instant now = clock.instant();
		SystemWarn warn = systemWarnRepository.save(new SystemWarn(null, admin.getId(), target.getId(),
				typeOrDefault(request.type()), cleanReason(request.content()), now,
				now.plus(cleanDuration(request.durationDays()), ChronoUnit.DAYS)));

		long activeWarns = systemWarnRepository.countActiveOfUser(target.getId(), now);
		boolean banned = activeWarns > MAX_SYSTEM_WARNS;
		if (banned) {
			lockAccount(target);
		}
		return new AdminWarnResultDTO(warn.getId(), activeWarns, MAX_SYSTEM_WARNS, banned);
	}

	@Transactional
	public void banUser(AuthenticatedFirebaseUser firebaseUser, Integer userId, AdminBanRequest request) {
		User admin = authenticationService.findCurrentAdmin(firebaseUser);
		User target = requireModeratableUser(admin, userId);
		if (!target.isActive()) {
			throw new ApiException(ErrorCode.TARGET_ALREADY_BANNED);
		}
		Instant now = clock.instant();
		systemWarnRepository.save(new SystemWarn(null, admin.getId(), target.getId(), typeOrDefault(request.type()),
				cleanReason(request.reason()), now, now.plus(BAN_RECORD_DAYS, ChronoUnit.DAYS)));
		lockAccount(target);
	}

	@Transactional
	public void unbanUser(AuthenticatedFirebaseUser firebaseUser, Integer userId) {
		User admin = authenticationService.findCurrentAdmin(firebaseUser);
		User target = requireModeratableUser(admin, userId);
		if (target.isActive()) {
			throw new ApiException(ErrorCode.TARGET_NOT_BANNED);
		}
		liftUserBan(target);
	}

	// Dùng chung với duyệt kháng cáo: mở khoá rồi vô hiệu mọi cảnh cáo để bộ đếm bắt đầu lại từ 0.
	void liftUserBan(User target) {
		target.unban();
		userRepository.save(target);
		systemWarnRepository.deactivateAllOfUser(target.getId());
	}

	@Transactional
	public AdminWarnResultDTO warnCommunity(AuthenticatedFirebaseUser firebaseUser, Integer communityId,
			AdminWarnRequest request) {
		User admin = authenticationService.findCurrentAdmin(firebaseUser);
		Community community = requireCommunity(communityId);
		if (!community.isActive()) {
			throw new ApiException(ErrorCode.TARGET_ALREADY_BANNED);
		}
		Instant now = clock.instant();
		SystemWarn warn = systemWarnRepository.save(new SystemWarn(community.getId(), admin.getId(),
				warneeIdOf(community, admin), typeOrDefault(request.type()), cleanReason(request.content()), now,
				now.plus(cleanDuration(request.durationDays()), ChronoUnit.DAYS)));

		long activeWarns = systemWarnRepository.countActiveOfCommunity(community.getId(), now);
		boolean banned = activeWarns > MAX_SYSTEM_WARNS;
		if (banned) {
			community.ban();
			communityRepository.save(community);
		}
		return new AdminWarnResultDTO(warn.getId(), activeWarns, MAX_SYSTEM_WARNS, banned);
	}

	@Transactional
	public void banCommunity(AuthenticatedFirebaseUser firebaseUser, Integer communityId, AdminBanRequest request) {
		User admin = authenticationService.findCurrentAdmin(firebaseUser);
		Community community = requireCommunity(communityId);
		if (!community.isActive()) {
			throw new ApiException(ErrorCode.TARGET_ALREADY_BANNED);
		}
		Instant now = clock.instant();
		systemWarnRepository.save(new SystemWarn(community.getId(), admin.getId(), warneeIdOf(community, admin),
				typeOrDefault(request.type()), cleanReason(request.reason()), now, now.plus(BAN_RECORD_DAYS, ChronoUnit.DAYS)));
		community.ban();
		communityRepository.save(community);
	}

	@Transactional
	public void unbanCommunity(AuthenticatedFirebaseUser firebaseUser, Integer communityId) {
		authenticationService.findCurrentAdmin(firebaseUser);
		Community community = requireCommunity(communityId);
		if (community.isActive()) {
			throw new ApiException(ErrorCode.TARGET_NOT_BANNED);
		}
		liftCommunityBan(community);
	}

	void liftCommunityBan(Community community) {
		community.unban();
		communityRepository.save(community);
		systemWarnRepository.deactivateAllOfCommunity(community.getId());
	}

	@Transactional
	public void deleteCommunity(AuthenticatedFirebaseUser firebaseUser, Integer communityId,
			DeleteCommunityRequest request) {
		authenticationService.findCurrentAdmin(firebaseUser);
		Community community = requireCommunity(communityId);
		if (request == null || !community.getName().equals(request.confirmName())) {
			throw new ApiException(ErrorCode.DELETE_CONFIRMATION_MISMATCH);
		}
		communityService.deleteWithData(community.getId());
	}

	private void lockAccount(User target) {
		target.ban();
		userRepository.save(target);
		sessionRevocationService.revokeAfterCommit(target.getFirebaseUid());
	}

	private User requireModeratableUser(User admin, Integer userId) {
		User target = userRepository.findById(userId).orElseThrow(() -> new ApiException(ErrorCode.PROFILE_NOT_FOUND));
		if (target.getId().equals(admin.getId())) {
			throw new ApiException(ErrorCode.CANNOT_MODERATE_SELF);
		}
		if (target.isAdmin()) {
			throw new ApiException(ErrorCode.CANNOT_MODERATE_ADMIN);
		}
		return target;
	}

	private Community requireCommunity(Integer communityId) {
		return communityRepository.findById(communityId)
				.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
	}

	// Cột warn_warneeid bắt buộc có giá trị; community bỏ hoang không có chủ thì ghi admin xử lý vào đó để vẫn cảnh cáo/khoá được.
	private Integer warneeIdOf(Community community, User admin) {
		return userCommunityRepository.findOwnerUserIdOf(community.getId()).orElse(admin.getId());
	}

	private ViolationType typeOrDefault(ViolationType type) {
		return type == null ? ViolationType.OTHER_VIOLATIONS : type;
	}

	private String cleanReason(String reason) {
		String trimmedReason = reason == null ? "" : reason.trim();
		if (trimmedReason.isEmpty()) {
			throw new ApiException(ErrorCode.WARN_CONTENT_EMPTY);
		}
		if (trimmedReason.codePointCount(0, trimmedReason.length()) > MAXIMUM_REASON_LENGTH) {
			throw new ApiException(ErrorCode.WARN_CONTENT_TOO_LONG);
		}
		return trimmedReason;
	}

	private int cleanDuration(Integer durationDays) {
		if (durationDays == null) {
			return DEFAULT_WARN_DURATION_DAYS;
		}
		if (durationDays < 1 || durationDays > MAXIMUM_WARN_DURATION_DAYS) {
			throw new ApiException(ErrorCode.WARN_DURATION_INVALID);
		}
		return durationDays;
	}

	private String requireStatus(String status) {
		String normalizedStatus = status == null ? "all" : status.toLowerCase(Locale.ROOT);
		if (!STATUS_FILTERS.contains(normalizedStatus)) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
		return normalizedStatus;
	}

	private String toPattern(String query) {
		String trimmedQuery = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
		// Người dùng gõ nguyên văn: "%" và "_" phải tìm đúng ký tự đó, không phải ký tự đại diện của LIKE.
		String escapedQuery = trimmedQuery.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
		return "%" + escapedQuery + "%";
	}

	private PageRequest toPageRequest(int page, int size) {
		return PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAXIMUM_PAGE_SIZE));
	}
}
