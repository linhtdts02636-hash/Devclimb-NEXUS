package com.devclimb.moderation;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.BannedMemberDTO;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.notification.NotificationEvent;
import com.devclimb.notification.NotificationKind;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.post.PostRepository;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.role.RoleService;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.user.User;

@Service
public class BanService {

	private final CommunityRepository communityRepository;
	private final UserCommunityRepository userCommunityRepository;
	private final AuthenticationService authenticationService;
	private final CommunityAccessService communityAccessService;
	private final RoleService roleService;
	private final PostRepository postRepository;
	private final AttachmentCleanupService attachmentCleanupService;
	private final NotificationPublisher notificationPublisher;

	public BanService(CommunityRepository communityRepository, UserCommunityRepository userCommunityRepository,
			AuthenticationService authenticationService, CommunityAccessService communityAccessService,
			RoleService roleService, PostRepository postRepository,
			AttachmentCleanupService attachmentCleanupService, NotificationPublisher notificationPublisher) {
		this.notificationPublisher = notificationPublisher;
		this.communityRepository = communityRepository;
		this.userCommunityRepository = userCommunityRepository;
		this.authenticationService = authenticationService;
		this.communityAccessService = communityAccessService;
		this.roleService = roleService;
		this.postRepository = postRepository;
		this.attachmentCleanupService = attachmentCleanupService;
	}

	@Transactional
	public void ban(AuthenticatedFirebaseUser firebaseUser, String communityName, Integer targetUserId) {
		User actor = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityName);
		UserCommunity target = communityAccessService.requireModerationOver(actor.getId(), community.getId(),
				targetUserId, CommunityPermission.BAN_MEMBERS);
		banMember(target);
	}

	// Cũng được WarnService gọi khi số cảnh cáo còn hiệu lực vượt giới hạn. Bài của người bị ban trong cộng đồng này bị xoá hết;
	// puzzle họ đã tạo và bài thảo luận puzzle không bị đụng tới.
	@Transactional
	public void banMember(UserCommunity target) {
		target.ban();
		userCommunityRepository.save(target);
		roleService.clearRolesOf(target.getId().userId(), target.getId().communityId());
		attachmentCleanupService.removeFilesOfAuthorInCommunity(target.getId().userId(), target.getId().communityId());
		postRepository.deleteByAuthorInCommunity(target.getId().userId(), target.getId().communityId());
		notificationPublisher.publish(NotificationEvent.toUsers(NotificationKind.BANNED, null,
				List.of(target.getId().userId()), target.getId().communityId(), null, null));
	}

	// Gỡ ban không đưa người đó trở lại cộng đồng; họ phải tham gia lại.
	@Transactional
	public void unban(AuthenticatedFirebaseUser firebaseUser, String communityName, Integer targetUserId) {
		User actor = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityName);
		communityAccessService.requirePermission(actor.getId(), community.getId(), CommunityPermission.BAN_MEMBERS);
		UserCommunity target = userCommunityRepository.findById(new UserCommunityId(targetUserId, community.getId()))
				.filter(UserCommunity::isBanned).orElseThrow(() -> new ApiException(ErrorCode.MEMBER_NOT_BANNED));
		target.unban();
		userCommunityRepository.save(target);
		notificationPublisher.publish(NotificationEvent.toUsers(NotificationKind.UNBANNED, actor.getId(),
				List.of(targetUserId), community.getId(), null, null));
	}

	@Transactional(readOnly = true)
	public List<BannedMemberDTO> listBanned(AuthenticatedFirebaseUser firebaseUser, String communityName) {
		User actor = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityName);
		communityAccessService.requirePermission(actor.getId(), community.getId(), CommunityPermission.BAN_MEMBERS);
		return userCommunityRepository.findBannedMembersOf(community.getId());
	}

	private Community findActiveCommunity(String communityName) {
		return communityRepository.findByNameAndActiveTrue(communityName)
				.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
	}
}
