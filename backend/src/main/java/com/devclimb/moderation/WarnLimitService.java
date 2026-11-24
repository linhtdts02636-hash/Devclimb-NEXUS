package com.devclimb.moderation;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.BannedMemberDTO;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

// Hạ giới hạn cảnh cáo có thể khiến người đang có nhiều cảnh cáo bị ban, nên việc đổi giới hạn đi qua đây thay vì CommunityService.update.
@Service
public class WarnLimitService {

	private final CommunityRepository communityRepository;
	private final CommunityWarnRepository communityWarnRepository;
	private final UserCommunityRepository userCommunityRepository;
	private final UserRepository userRepository;
	private final AuthenticationService authenticationService;
	private final BanService banService;
	private final Clock clock;

	@Autowired
	public WarnLimitService(CommunityRepository communityRepository, CommunityWarnRepository communityWarnRepository,
			UserCommunityRepository userCommunityRepository, UserRepository userRepository,
			AuthenticationService authenticationService, BanService banService) {
		this(communityRepository, communityWarnRepository, userCommunityRepository, userRepository,
				authenticationService, banService, Clock.systemUTC());
	}

	// Cho phép test cố định thời gian để biết cảnh cáo nào còn hiệu lực.
	WarnLimitService(CommunityRepository communityRepository, CommunityWarnRepository communityWarnRepository,
			UserCommunityRepository userCommunityRepository, UserRepository userRepository,
			AuthenticationService authenticationService, BanService banService, Clock clock) {
		this.communityRepository = communityRepository;
		this.communityWarnRepository = communityWarnRepository;
		this.userCommunityRepository = userCommunityRepository;
		this.userRepository = userRepository;
		this.authenticationService = authenticationService;
		this.banService = banService;
		this.clock = clock;
	}

	// Xem trước: những ai sẽ bị ban nếu giới hạn đổi thành newLimit mà không gỡ cảnh cáo nào.
	@Transactional(readOnly = true)
	public List<OverLimitMemberDTO> listOverLimit(AuthenticatedFirebaseUser firebaseUser, String communityName,
			Integer newLimit) {
		User actor = authenticationService.findCurrentUser(firebaseUser);
		Community community = requireOwnedCommunity(communityName, actor);
		int limit = requireValidLimit(newLimit);
		Map<Integer, List<CommunityWarn>> overLimit = groupOverLimit(
				communityWarnRepository.findByCommunityIdAndEndDateAfterOrderByStartDateAsc(community.getId(),
						clock.instant()),
				limit, community.getId());
		return describe(overLimit);
	}

	@Transactional
	public MaxWarnsChangeDTO changeLimit(AuthenticatedFirebaseUser firebaseUser, String communityName,
			ChangeMaxWarnsRequest request) {
		User actor = authenticationService.findCurrentUser(firebaseUser);
		Community community = requireOwnedCommunity(communityName, actor);
		int limit = requireValidLimit(request == null ? null : request.maxWarns());
		Instant now = clock.instant();
		List<CommunityWarn> activeWarns = new ArrayList<>(
				communityWarnRepository.findByCommunityIdAndEndDateAfterOrderByStartDateAsc(community.getId(), now));

		Set<Integer> endedIds = new HashSet<>(request.endedWarnIds() == null ? List.of() : request.endedWarnIds());
		Map<Integer, CommunityWarn> activeById = activeWarns.stream()
				.collect(Collectors.toMap(CommunityWarn::getId, Function.identity()));
		for (Integer endedId : endedIds) {
			CommunityWarn warn = activeById.get(endedId);
			if (warn == null) {
				throw new ApiException(ErrorCode.WARN_NOT_FOUND);
			}
			warn.endNow(now);
		}
		activeWarns.removeIf(warn -> endedIds.contains(warn.getId()));

		community.changeMaxWarns(limit);

		List<BannedMemberDTO> bannedMembers = new ArrayList<>();
		for (Integer userId : groupOverLimit(activeWarns, limit, community.getId()).keySet()) {
			UserCommunity member = userCommunityRepository.findById(new UserCommunityId(userId, community.getId()))
					.orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_FOUND));
			banService.banMember(member);
			User bannedUser = userRepository.findById(userId).orElseThrow();
			bannedMembers.add(new BannedMemberDTO(userId, bannedUser.getName(), bannedUser.getImageUrl()));
		}
		return new MaxWarnsChangeDTO(limit, bannedMembers);
	}

	// Chỉ tính thành viên hiện tại: người đã rời hoặc đã bị ban không cần ban thêm.
	private Map<Integer, List<CommunityWarn>> groupOverLimit(List<CommunityWarn> activeWarns, int limit,
			Integer communityId) {
		Map<Integer, List<CommunityWarn>> byUser = new LinkedHashMap<>();
		for (CommunityWarn warn : activeWarns) {
			byUser.computeIfAbsent(warn.getUserId(), userId -> new ArrayList<>()).add(warn);
		}
		byUser.entrySet().removeIf(entry -> entry.getValue().size() <= limit || !userCommunityRepository
				.existsByIdUserIdAndIdCommunityIdAndMemberTrue(entry.getKey(), communityId));
		return byUser;
	}

	private List<OverLimitMemberDTO> describe(Map<Integer, List<CommunityWarn>> overLimit) {
		Map<Integer, User> usersById = userRepository.findAllById(overLimit.keySet()).stream()
				.collect(Collectors.toMap(User::getId, Function.identity()));
		return overLimit.entrySet().stream().map(entry -> {
			User user = usersById.get(entry.getKey());
			return new OverLimitMemberDTO(entry.getKey(), user.getName(), user.getImageUrl(),
					entry.getValue().stream().map(ActiveWarnDTO::of).toList());
		}).toList();
	}

	private Community requireOwnedCommunity(String communityName, User actor) {
		Community community = communityRepository.findByNameAndActiveTrue(communityName)
				.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
		boolean isOwner = userCommunityRepository.findById(new UserCommunityId(actor.getId(), community.getId()))
				.filter(UserCommunity::isMember).map(UserCommunity::isOwner).orElse(false);
		if (!isOwner) {
			throw new ApiException(ErrorCode.COMMUNITY_FORBIDDEN);
		}
		return community;
	}

	private int requireValidLimit(Integer limit) {
		if (limit == null || limit < Community.MINIMUM_MAX_WARNS || limit > Community.MAXIMUM_MAX_WARNS) {
			throw new ApiException(ErrorCode.MAX_WARNS_INVALID);
		}
		return limit;
	}
}
