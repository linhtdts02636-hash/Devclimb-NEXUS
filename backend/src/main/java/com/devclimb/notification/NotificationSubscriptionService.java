package com.devclimb.notification;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

// Chuông trên hồ sơ người dùng và đăng ký "nhận bài mới" của cộng đồng. Hoàn toàn độc lập với follow.
@Service
public class NotificationSubscriptionService {

	private final NotificationSubscriptionRepository subscriptionRepository;
	private final AuthenticationService authenticationService;
	private final UserRepository userRepository;
	private final CommunityRepository communityRepository;
	private final UserCommunityRepository userCommunityRepository;

	public NotificationSubscriptionService(NotificationSubscriptionRepository subscriptionRepository,
			AuthenticationService authenticationService, UserRepository userRepository,
			CommunityRepository communityRepository, UserCommunityRepository userCommunityRepository) {
		this.subscriptionRepository = subscriptionRepository;
		this.authenticationService = authenticationService;
		this.userRepository = userRepository;
		this.communityRepository = communityRepository;
		this.userCommunityRepository = userCommunityRepository;
	}

	@Transactional(readOnly = true)
	public SubscriptionStatusDTO userBellStatus(AuthenticatedFirebaseUser firebaseUser, Integer targetUserId) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		return status(user, SubscriptionTarget.USER, targetUserId);
	}

	@Transactional
	public SubscriptionStatusDTO ringUserBell(AuthenticatedFirebaseUser firebaseUser, Integer targetUserId) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		if (user.getId().equals(targetUserId)) {
			throw new ApiException(ErrorCode.CANNOT_FOLLOW_SELF);
		}
		if (!userRepository.existsById(targetUserId)) {
			throw new ApiException(ErrorCode.PROFILE_NOT_FOUND);
		}
		subscriptionRepository.subscribe(user.getId(), SubscriptionTarget.USER.name(), targetUserId);
		return new SubscriptionStatusDTO(true);
	}

	@Transactional
	public SubscriptionStatusDTO muteUserBell(AuthenticatedFirebaseUser firebaseUser, Integer targetUserId) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		subscriptionRepository.deleteById(new NotificationSubscriptionId(user.getId(), SubscriptionTarget.USER,
				targetUserId));
		return new SubscriptionStatusDTO(false);
	}

	@Transactional(readOnly = true)
	public SubscriptionStatusDTO communityStatus(AuthenticatedFirebaseUser firebaseUser, String communityName) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		return status(user, SubscriptionTarget.COMMUNITY, findActiveCommunity(communityName).getId());
	}

	@Transactional
	public SubscriptionStatusDTO subscribeToCommunity(AuthenticatedFirebaseUser firebaseUser,
			String communityName) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityName);
		if (!userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(user.getId(),
				community.getId())) {
			throw new ApiException(ErrorCode.NOT_A_MEMBER);
		}
		subscriptionRepository.subscribe(user.getId(), SubscriptionTarget.COMMUNITY.name(), community.getId());
		return new SubscriptionStatusDTO(true);
	}

	@Transactional
	public SubscriptionStatusDTO unsubscribeFromCommunity(AuthenticatedFirebaseUser firebaseUser,
			String communityName) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityName);
		subscriptionRepository.deleteById(new NotificationSubscriptionId(user.getId(), SubscriptionTarget.COMMUNITY,
				community.getId()));
		return new SubscriptionStatusDTO(false);
	}

	private SubscriptionStatusDTO status(User user, SubscriptionTarget target, Integer targetId) {
		return new SubscriptionStatusDTO(
				subscriptionRepository.existsById(new NotificationSubscriptionId(user.getId(), target, targetId)));
	}

	private Community findActiveCommunity(String communityName) {
		return communityRepository.findByNameAndActiveTrue(communityName)
				.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
	}
}
