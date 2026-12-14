package com.devclimb.appeal;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.admin.SystemWarn;
import com.devclimb.admin.SystemWarnRepository;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.user.User;

// Người nhận cảnh cáo kháng cáo tại đây. Dùng findCurrentUserAllowBanned vì người bị khoá vẫn phải kháng cáo được.
@Service
public class AppealService {

	private static final int MAXIMUM_CONTENT_LENGTH = 1000;

	private final AuthenticationService authenticationService;
	private final SystemWarnRepository systemWarnRepository;
	private final AppealRepository appealRepository;
	private final CommunityRepository communityRepository;
	private final Clock clock;

	@Autowired
	public AppealService(AuthenticationService authenticationService, SystemWarnRepository systemWarnRepository,
			AppealRepository appealRepository, CommunityRepository communityRepository) {
		this(authenticationService, systemWarnRepository, appealRepository, communityRepository, Clock.systemUTC());
	}

	AppealService(AuthenticationService authenticationService, SystemWarnRepository systemWarnRepository,
			AppealRepository appealRepository, CommunityRepository communityRepository, Clock clock) {
		this.authenticationService = authenticationService;
		this.systemWarnRepository = systemWarnRepository;
		this.appealRepository = appealRepository;
		this.communityRepository = communityRepository;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public List<MyWarnDTO> listMine(AuthenticatedFirebaseUser firebaseUser) {
		User user = authenticationService.findCurrentUserAllowBanned(firebaseUser);
		List<SystemWarn> warns = systemWarnRepository.findActiveOfWarnee(user.getId(), clock.instant());
		if (warns.isEmpty()) {
			return List.of();
		}
		Map<Integer, Community> communities = communityRepository
				.findAllById(warns.stream().map(SystemWarn::getCommunityId).filter(Objects::nonNull).distinct().toList())
				.stream().collect(Collectors.toMap(Community::getId, Function.identity()));
		Map<Integer, Appeal> appeals = appealRepository
				.findByWarnIdIn(warns.stream().map(SystemWarn::getId).toList()).stream()
				.collect(Collectors.toMap(Appeal::getWarnId, Function.identity()));

		// Danh sách đã xếp mới nhất trước; với đối tượng đang bị khoá, chỉ cảnh cáo đầu tiên của đối tượng đó được kháng cáo.
		Set<Optional<Integer>> scopesAlreadySeen = new HashSet<>();
		return warns.stream().map(warn -> {
			Community community = communities.get(warn.getCommunityId());
			boolean banned = isBanned(user, community, warn);
			boolean isLatestOfScope = scopesAlreadySeen.add(Optional.ofNullable(warn.getCommunityId()));
			Appeal appeal = appeals.get(warn.getId());
			return new MyWarnDTO(warn.getId(), warn.getType(), warn.getReason(), warn.getStartDate(), warn.getEndDate(),
					warn.getCommunityId(), community == null ? null : community.getName(), banned,
					appeal == null && (!banned || isLatestOfScope), appeal == null ? null : appeal.getStatus(),
					appeal == null ? null : appeal.getContent());
		}).toList();
	}

	@Transactional
	public void create(AuthenticatedFirebaseUser firebaseUser, CreateAppealRequest request) {
		User user = authenticationService.findCurrentUserAllowBanned(firebaseUser);
		if (request == null || request.warnId() == null || request.content() == null || request.content().isBlank()) {
			throw new ApiException(ErrorCode.APPEAL_INVALID);
		}
		String content = request.content().strip();
		if (content.length() > MAXIMUM_CONTENT_LENGTH) {
			throw new ApiException(ErrorCode.APPEAL_CONTENT_TOO_LONG);
		}
		Instant now = clock.instant();
		SystemWarn warn = systemWarnRepository.findById(request.warnId())
				.filter(found -> found.getWarneeId().equals(user.getId()))
				.orElseThrow(() -> new ApiException(ErrorCode.APPEAL_WARN_NOT_FOUND));
		if (!warn.isActive() || !warn.getEndDate().isAfter(now)) {
			throw new ApiException(ErrorCode.APPEAL_WARN_NOT_APPEALABLE);
		}
		if (appealRepository.existsByWarnId(warn.getId())) {
			throw new ApiException(ErrorCode.APPEAL_ALREADY_EXISTS);
		}
		Community community = warn.getCommunityId() == null ? null
				: communityRepository.findById(warn.getCommunityId()).orElse(null);
		if (isBanned(user, community, warn) && !isLatestActiveOfScope(user, warn, now)) {
			throw new ApiException(ErrorCode.APPEAL_ONLY_LATEST);
		}
		try {
			appealRepository.saveAndFlush(new Appeal(warn.getId(), user.getId(), content));
		} catch (DataIntegrityViolationException exception) {
			throw new ApiException(ErrorCode.APPEAL_ALREADY_EXISTS);
		}
	}

	private boolean isBanned(User user, Community community, SystemWarn warn) {
		return warn.getCommunityId() == null ? !user.isActive() : community != null && !community.isActive();
	}

	private boolean isLatestActiveOfScope(User user, SystemWarn warn, Instant now) {
		return systemWarnRepository.findActiveOfWarnee(user.getId(), now).stream()
				.filter(candidate -> Objects.equals(candidate.getCommunityId(), warn.getCommunityId()))
				.findFirst().map(latest -> latest.getId().equals(warn.getId())).orElse(false);
	}
}
