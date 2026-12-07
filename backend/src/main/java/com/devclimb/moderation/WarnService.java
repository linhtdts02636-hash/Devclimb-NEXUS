package com.devclimb.moderation;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.notification.NotificationEvent;
import com.devclimb.notification.NotificationKind;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.post.Post;
import com.devclimb.post.PostRepository;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

@Service
public class WarnService {

	static final int DEFAULT_DURATION_DAYS = 90;
	static final int MAXIMUM_DURATION_DAYS = 365;
	static final int MAXIMUM_CONTENT_LENGTH = 1000;
	static final int MAXIMUM_POST_TITLE_LENGTH = 120;

	private final CommunityRepository communityRepository;
	private final CommunityWarnRepository communityWarnRepository;
	private final AuthenticationService authenticationService;
	private final CommunityAccessService communityAccessService;
	private final BanService banService;
	private final PostRepository postRepository;
	private final UserRepository userRepository;
	private final AttachmentCleanupService attachmentCleanupService;
	private final Clock clock;
	private final NotificationPublisher notificationPublisher;

	@Autowired
	public WarnService(CommunityRepository communityRepository, CommunityWarnRepository communityWarnRepository,
			AuthenticationService authenticationService, CommunityAccessService communityAccessService,
			BanService banService, PostRepository postRepository, UserRepository userRepository,
			AttachmentCleanupService attachmentCleanupService, NotificationPublisher notificationPublisher) {
		this(communityRepository, communityWarnRepository, authenticationService, communityAccessService, banService,
				postRepository, userRepository, attachmentCleanupService, notificationPublisher, Clock.systemUTC());
	}

	// Cho phép test cố định thời gian để kiểm tra ngày hết hạn.
	WarnService(CommunityRepository communityRepository, CommunityWarnRepository communityWarnRepository,
			AuthenticationService authenticationService, CommunityAccessService communityAccessService,
			BanService banService, PostRepository postRepository, UserRepository userRepository,
			AttachmentCleanupService attachmentCleanupService, NotificationPublisher notificationPublisher,
			Clock clock) {
		this.notificationPublisher = notificationPublisher;
		this.communityRepository = communityRepository;
		this.communityWarnRepository = communityWarnRepository;
		this.authenticationService = authenticationService;
		this.communityAccessService = communityAccessService;
		this.banService = banService;
		this.postRepository = postRepository;
		this.userRepository = userRepository;
		this.attachmentCleanupService = attachmentCleanupService;
		this.clock = clock;
	}

	// Giới hạn 3: ba cảnh cáo còn hiệu lực vẫn được ở lại, cảnh cáo thứ tư bị ban ngay.
	@Transactional
	public WarnDTO warn(AuthenticatedFirebaseUser firebaseUser, String communityName, Integer targetUserId,
			WarnRequest request) {
		User actor = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityName);
		UserCommunity target = communityAccessService.requireModerationOver(actor.getId(), community.getId(),
				targetUserId, CommunityPermission.WARN_MEMBERS);
		if (!target.isMember()) {
			throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
		}

		String content = requireContent(request == null ? null : request.content());
		int durationDays = requireDuration(request == null ? null : request.durationDays());
		Post sourcePost = findSourcePost(request == null ? null : request.postId(), community, targetUserId);
		Instant now = clock.instant();

		// Phải đếm trước khi lưu: query đếm tự flush bản ghi mới, đếm sau rồi cộng một sẽ tính warn mới hai lần.
		long activeWarns = communityWarnRepository.countByCommunityIdAndUserIdAndEndDateAfter(community.getId(),
				targetUserId, now) + 1;
		CommunityWarn warn = communityWarnRepository.save(new CommunityWarn(targetUserId, actor.getId(),
				community.getId(), content, now, now.plus(Duration.ofDays(durationDays)),
				sourcePost == null ? null : sourcePost.getId(), snapshotTitleOf(sourcePost),
				sourcePost == null ? null : sourcePost.getContent()));
		// Bài vi phạm bị gỡ ngay; cwarn_postid về null nhờ khoá ngoại, còn tiêu đề và nội dung đã được chụp ở trên.
		if (sourcePost != null) {
			attachmentCleanupService.removeFilesOfPost(sourcePost.getId());
			postRepository.delete(sourcePost);
		}
		notificationPublisher.publish(NotificationEvent.toUsers(NotificationKind.WARNED, actor.getId(),
				List.of(targetUserId), community.getId(), null, null));
		boolean banned = activeWarns > community.getMaxWarns();
		if (banned) {
			banService.banMember(target);
		}
		return WarnDTO.of(warn, actor.getName(), activeWarns, community.getMaxWarns(), banned);
	}

	@Transactional(readOnly = true)
	public List<WarnDTO> listActiveWarns(AuthenticatedFirebaseUser firebaseUser, String communityName,
			Integer targetUserId) {
		User actor = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityName);
		communityAccessService.requirePermission(actor.getId(), community.getId(), CommunityPermission.WARN_MEMBERS);
		return describe(communityWarnRepository.findByCommunityIdAndUserIdAndEndDateAfterOrderByStartDateDesc(
				community.getId(), targetUserId, clock.instant()));
	}

	// Cảnh cáo còn hiệu lực của chính người đang xem, để họ biết mình bị cảnh cáo vì gì, bởi ai và vì bài nào.
	@Transactional(readOnly = true)
	public List<WarnDTO> listMyActiveWarns(AuthenticatedFirebaseUser firebaseUser, String communityName) {
		User viewer = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityName);
		return describe(communityWarnRepository.findByCommunityIdAndUserIdAndEndDateAfterOrderByStartDateDesc(
				community.getId(), viewer.getId(), clock.instant()));
	}

	private List<WarnDTO> describe(List<CommunityWarn> warns) {
		Map<Integer, String> warnerNames = userRepository
				.findAllById(warns.stream().map(CommunityWarn::getWarnerId).distinct().toList()).stream()
				.collect(Collectors.toMap(User::getId, User::getName, (first, second) -> first));
		return warns.stream().map(warn -> WarnDTO.of(warn, warnerNames.get(warn.getWarnerId()))).toList();
	}

	// Bài phải thuộc đúng cộng đồng này và do chính người bị cảnh cáo viết, nếu không mod có thể gắn bài của người khác vào cảnh cáo.
	private Post findSourcePost(Integer postId, Community community, Integer targetUserId) {
		if (postId == null) {
			return null;
		}
		Post post = postRepository.findById(postId).orElseThrow(() -> new ApiException(ErrorCode.WARN_POST_INVALID));
		// Bài thảo luận puzzle không thuộc cộng đồng nào (community null) nên không thể gắn vào cảnh cáo của cộng đồng.
		if (post.getCommunity() == null || !post.getCommunity().getId().equals(community.getId())
				|| !post.getAuthor().getId().equals(targetUserId)) {
			throw new ApiException(ErrorCode.WARN_POST_INVALID);
		}
		return post;
	}

	// Bình luận không có tiêu đề nên lấy đoạn đầu nội dung; bài có tiêu đề thì dùng tiêu đề.
	private String snapshotTitleOf(Post post) {
		if (post == null) {
			return null;
		}
		String title = post.getTitle() == null ? "" : post.getTitle().strip();
		String text = title.isEmpty() ? post.getContent().strip() : title;
		if (text.codePointCount(0, text.length()) <= MAXIMUM_POST_TITLE_LENGTH) {
			return text;
		}
		return text.substring(0, text.offsetByCodePoints(0, MAXIMUM_POST_TITLE_LENGTH)) + "…";
	}

	private Community findActiveCommunity(String communityName) {
		return communityRepository.findByNameAndActiveTrue(communityName)
				.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
	}

	private String requireContent(String content) {
		String trimmedContent = content == null ? "" : content.strip();
		if (trimmedContent.isEmpty()) {
			throw new ApiException(ErrorCode.WARN_CONTENT_EMPTY);
		}
		if (trimmedContent.codePointCount(0, trimmedContent.length()) > MAXIMUM_CONTENT_LENGTH) {
			throw new ApiException(ErrorCode.WARN_CONTENT_TOO_LONG);
		}
		return trimmedContent;
	}

	private int requireDuration(Integer durationDays) {
		if (durationDays == null) {
			return DEFAULT_DURATION_DAYS;
		}
		if (durationDays < 1 || durationDays > MAXIMUM_DURATION_DAYS) {
			throw new ApiException(ErrorCode.WARN_DURATION_INVALID);
		}
		return durationDays;
	}
}
