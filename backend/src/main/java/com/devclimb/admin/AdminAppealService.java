package com.devclimb.admin;

import java.time.Clock;
import java.util.Objects;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.appeal.Appeal;
import com.devclimb.appeal.AppealRepository;
import com.devclimb.appeal.AppealStatus;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

// Quản trị viên duyệt kháng cáo. Duyệt kháng cáo của đối tượng đang bị khoá thì gỡ khoá; còn lại chỉ vô hiệu cảnh cáo đó.
@Service
public class AdminAppealService {

	private static final int MAXIMUM_PAGE_SIZE = 100;
	private static final Set<String> STATUS_FILTERS = Set.of("ALL", "PENDING", "APPROVED", "REJECTED");

	private final AuthenticationService authenticationService;
	private final AppealRepository appealRepository;
	private final SystemWarnRepository systemWarnRepository;
	private final UserRepository userRepository;
	private final CommunityRepository communityRepository;
	private final AdminModerationService moderationService;
	private final Clock clock;

	@Autowired
	public AdminAppealService(AuthenticationService authenticationService, AppealRepository appealRepository,
			SystemWarnRepository systemWarnRepository, UserRepository userRepository,
			CommunityRepository communityRepository, AdminModerationService moderationService) {
		this(authenticationService, appealRepository, systemWarnRepository, userRepository, communityRepository,
				moderationService, Clock.systemUTC());
	}

	AdminAppealService(AuthenticationService authenticationService, AppealRepository appealRepository,
			SystemWarnRepository systemWarnRepository, UserRepository userRepository,
			CommunityRepository communityRepository, AdminModerationService moderationService, Clock clock) {
		this.authenticationService = authenticationService;
		this.appealRepository = appealRepository;
		this.systemWarnRepository = systemWarnRepository;
		this.userRepository = userRepository;
		this.communityRepository = communityRepository;
		this.moderationService = moderationService;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public AdminPageDTO<AdminAppealDTO> list(AuthenticatedFirebaseUser firebaseUser, String status, int page, int size) {
		authenticationService.findCurrentAdmin(firebaseUser);
		String statusFilter = status == null ? "ALL" : status.toUpperCase();
		if (!STATUS_FILTERS.contains(statusFilter)) {
			throw new ApiException(ErrorCode.APPEAL_STATUS_INVALID);
		}
		int safeSize = Math.min(Math.max(size, 1), MAXIMUM_PAGE_SIZE);
		return AdminPageDTO.of(appealRepository.search(statusFilter, PageRequest.of(Math.max(page, 0), safeSize)));
	}

	@Transactional(readOnly = true)
	public long countPending(AuthenticatedFirebaseUser firebaseUser) {
		authenticationService.findCurrentAdmin(firebaseUser);
		return appealRepository.countByStatus(AppealStatus.PENDING);
	}

	@Transactional
	public void changeStatus(AuthenticatedFirebaseUser firebaseUser, Integer appealId, AdminAppealStatusRequest request) {
		User admin = authenticationService.findCurrentAdmin(firebaseUser);
		if (request == null || request.status() == null || request.status() == AppealStatus.PENDING) {
			throw new ApiException(ErrorCode.APPEAL_STATUS_INVALID);
		}
		Appeal appeal = appealRepository.findByIdForUpdate(appealId)
				.orElseThrow(() -> new ApiException(ErrorCode.APPEAL_NOT_FOUND));
		if (appeal.getStatus() != AppealStatus.PENDING) {
			throw new ApiException(ErrorCode.APPEAL_ALREADY_CLOSED);
		}
		if (request.status() == AppealStatus.APPROVED) {
			approve(appeal);
		}
		appeal.close(request.status(), admin.getId(), clock.instant());
	}

	// Chỉ cảnh cáo mới nhất của phạm vi mới gỡ được khoá: kháng cáo cảnh cáo cũ không được gỡ khoá do cảnh cáo sau đó gây ra.
	private void approve(Appeal appeal) {
		SystemWarn warn = systemWarnRepository.findById(appeal.getWarnId())
				.orElseThrow(() -> new ApiException(ErrorCode.APPEAL_WARN_NOT_FOUND));
		if (warn.getCommunityId() == null) {
			User target = userRepository.findById(warn.getWarneeId())
					.orElseThrow(() -> new ApiException(ErrorCode.PROFILE_NOT_FOUND));
			if (!target.isActive() && isLatestActiveOfScope(warn)) {
				moderationService.liftUserBan(target);
				return;
			}
		} else {
			Community community = communityRepository.findById(warn.getCommunityId())
					.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
			if (!community.isActive() && isLatestActiveOfScope(warn)) {
				moderationService.liftCommunityBan(community);
				return;
			}
		}
		warn.deactivate();
		systemWarnRepository.save(warn);
	}

	private boolean isLatestActiveOfScope(SystemWarn warn) {
		return systemWarnRepository.findActiveOfWarnee(warn.getWarneeId()).stream()
				.filter(candidate -> Objects.equals(candidate.getCommunityId(), warn.getCommunityId()))
				.findFirst().map(latest -> latest.getId().equals(warn.getId())).orElse(false);
	}
}
