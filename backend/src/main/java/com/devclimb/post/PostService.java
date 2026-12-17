package com.devclimb.post;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.notification.Mentions;
import com.devclimb.notification.NotificationEvent;
import com.devclimb.notification.NotificationKind;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.posttag.PostTagService;
import com.devclimb.upload.Attachment;
import com.devclimb.upload.AttachmentDTO;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.upload.AttachmentRequest;
import com.devclimb.upload.AttachmentType;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.puzzle.Puzzle;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.reaction.ReactionService;
import com.devclimb.reaction.ReactionSummaryDTO;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.role.MemberRoleDTO;
import com.devclimb.role.RoleService;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.submission.SubmissionStatus;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.upload.PostAttachmentUploadService;
import com.devclimb.user.User;

@Service
public class PostService {

	private static final int MAXIMUM_TITLE_LENGTH = 255;
	private static final int MAXIMUM_CONTENT_LENGTH = 2000;
	private static final int PAGE_SIZE = 20;
	private static final int MAXIMUM_ATTACHMENTS = 10;
	private static final int MAXIMUM_ATTACHMENT_NAME_LENGTH = 255;

	private final PostRepository postRepository;
	private final CommunityRepository communityRepository;
	private final UserCommunityRepository userCommunityRepository;
	private final PuzzleRepository puzzleRepository;
	private final SubmissionRepository submissionRepository;
	private final AuthenticationService authenticationService;
	private final CommunityAccessService communityAccessService;
	private final RoleService roleService;
	private final ReactionService reactionService;
	private final AttachmentRepository attachmentRepository;
	private final PostAttachmentUploadService postAttachmentUploadService;
	private final AttachmentCleanupService attachmentCleanupService;
	private final NotificationPublisher notificationPublisher;
	private final PostTagService postTagService;

	public PostService(PostRepository postRepository, CommunityRepository communityRepository,
			UserCommunityRepository userCommunityRepository, PuzzleRepository puzzleRepository,
			SubmissionRepository submissionRepository, AuthenticationService authenticationService,
			CommunityAccessService communityAccessService, RoleService roleService,
			ReactionService reactionService, AttachmentRepository attachmentRepository,
			PostAttachmentUploadService postAttachmentUploadService, AttachmentCleanupService attachmentCleanupService,
			NotificationPublisher notificationPublisher) {
		this(postRepository, communityRepository, userCommunityRepository, puzzleRepository, submissionRepository,
				authenticationService, communityAccessService, roleService, reactionService, attachmentRepository,
				postAttachmentUploadService, attachmentCleanupService, notificationPublisher, null);
	}

	@Autowired
	public PostService(PostRepository postRepository, CommunityRepository communityRepository,
			UserCommunityRepository userCommunityRepository, PuzzleRepository puzzleRepository,
			SubmissionRepository submissionRepository, AuthenticationService authenticationService,
			CommunityAccessService communityAccessService, RoleService roleService,
			ReactionService reactionService, AttachmentRepository attachmentRepository,
			PostAttachmentUploadService postAttachmentUploadService, AttachmentCleanupService attachmentCleanupService,
			NotificationPublisher notificationPublisher, PostTagService postTagService) {
		this.notificationPublisher = notificationPublisher;
		this.postRepository = postRepository;
		this.communityRepository = communityRepository;
		this.userCommunityRepository = userCommunityRepository;
		this.puzzleRepository = puzzleRepository;
		this.submissionRepository = submissionRepository;
		this.authenticationService = authenticationService;
		this.communityAccessService = communityAccessService;
		this.roleService = roleService;
		this.reactionService = reactionService;
		this.attachmentRepository = attachmentRepository;
		this.attachmentCleanupService = attachmentCleanupService;
		this.postAttachmentUploadService = postAttachmentUploadService;
		this.postTagService = postTagService;
	}

	@Transactional
	public PostDTO create(AuthenticatedFirebaseUser firebaseUser, Integer communityId, CreatePostRequest request) {
		// Luồng tạo bài: xác thực user -> tìm cộng đồng đang hoạt động -> kiểm tra thành viên
		// -> validate tiêu đề/nội dung/mention/file -> lưu bài -> đồng bộ tag -> dọn thông báo.
		User author = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityId);
		requireMembership(author, communityId);
		String title = validateTitle(request.title());
		String content = requireContent(request.content());
		Mentions mentions = Mentions.parse(content);
		requireMentionsAllowed(author, communityId, mentions);
		// Kiểm tra từng file đính kèm trước khi lưu bài để transaction không tạo bài mồ côi khi file không hợp lệ.
		List<AttachmentRequest> attachmentRequests = requireValidAttachments(author, communityId,
				request.attachments());

		Post saved = postRepository.save(new Post(author, community, title, content));
		if (postTagService != null) {
			postTagService.syncPostTags(saved, content);
		}
		attachmentRepository.saveAll(attachmentRequests.stream()
				.map(attachment -> toAttachment(saved, attachment)).toList());
		publishNewPostNotifications(author, communityId, saved, mentions);
		return withAuthorRole(PostDTO.of(saved), author.getId());
	}

	// Lọc mọi mention: giới hạn số người, thành viên phải thuộc cùng cộng đồng và @everyone cần quyền MENTION_EVERYONE.
	private void requireMentionsAllowed(User author, Integer communityId, Mentions mentions) {
		if (mentions.isEmpty()) {
			return;
		}
		if (mentions.userIds().size() > Mentions.MAXIMUM_USER_MENTIONS) {
			throw new ApiException(ErrorCode.MENTION_TARGET_INVALID);
		}
		if (mentions.needsBroadcastPermission()
				&& !communityAccessService.hasPermission(author.getId(), communityId,
						CommunityPermission.MENTION_EVERYONE)) {
			throw new ApiException(ErrorCode.MENTION_NOT_ALLOWED);
		}
		for (Integer mentionedUserId : mentions.userIds()) {
			if (!userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(mentionedUserId,
					communityId)) {
				throw new ApiException(ErrorCode.MENTION_TARGET_INVALID);
			}
		}
	}

	// Sửa bài không gửi thông báo mặc định, nhưng không được thêm mention mới vi phạm quyền hoặc phạm vi cộng đồng.
	private void validateMentionsOnEdit(User user, Post post, String content) {
		Mentions mentions = Mentions.parse(content);
		if (post.getCommunity() == null) {
			if (!mentions.isEmpty()) {
				throw new ApiException(ErrorCode.MENTION_NOT_SUPPORTED);
			}
			return;
		}
		requireMentionsAllowed(user, post.getCommunity().getId(), mentions);
	}

	private void publishNewPostNotifications(User author, Integer communityId, Post post, Mentions mentions) {
		if (mentions.everyone()) {
			// @everyone đã phủ toàn bộ thành viên, kể cả người đăng ký, nên không gửi thêm thông báo bài mới.
			notificationPublisher.publish(NotificationEvent.mention(NotificationKind.MENTION_EVERYONE,
					author.getId(), List.of(), true, List.of(), List.of(), communityId, post.getId()));
			return;
		}
		if (!mentions.userIds().isEmpty()) {
			notificationPublisher.publish(NotificationEvent.mention(NotificationKind.MENTION, author.getId(),
					mentions.userIdList(), false, List.of(), List.of(), communityId, post.getId()));
		}
		if (!mentions.roleIds().isEmpty()) {
			notificationPublisher.publish(NotificationEvent.mention(NotificationKind.MENTION_ROLE, author.getId(),
					List.of(), false, mentions.roleIdList(), mentions.userIdList(), communityId, post.getId()));
		}
		// Người giữ vai trò đã được nhắc qua MENTION_ROLE nên không nhận thêm NEW_POST trùng lặp.
		notificationPublisher.publish(NotificationEvent.toSubscribers(NotificationKind.NEW_POST, author.getId(),
				mentions.userIdList(), communityId, post.getId(), null, null)
				.withExcludedRoles(mentions.roleIdList()));
	}

	@Transactional
	public PostDTO update(AuthenticatedFirebaseUser firebaseUser, Integer postId, UpdatePostRequest request) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Post post = findPost(postId);
		requireAuthor(post, user);

		String trimmedContent = requireContent(request.content());
		String trimmedTitle = validateTitle(request.title());
		validateMentionsOnEdit(user, post, trimmedContent);

		// Không đánh dấu "đã chỉnh sửa" nếu tiêu đề và nội dung gửi lên không thay đổi.
		if (Objects.equals(post.getTitle(), trimmedTitle)
				&& Objects.equals(post.getContent(), trimmedContent)) {
			return withAuthorRole(PostDTO.of(post), user.getId());
		}

		post.update(trimmedTitle, trimmedContent);
		Post saved = postRepository.save(post);
		if (postTagService != null) {
			postTagService.syncPostTags(saved, trimmedContent);
		}
		return withAuthorRole(PostDTO.of(saved), user.getId());
	}

	@Transactional
	public PostDTO setPinned(AuthenticatedFirebaseUser firebaseUser, Integer postId, boolean pinned) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Post post = findPost(postId);
		if (post.getCommunity() == null) {
			throw new ApiException(ErrorCode.POST_FORBIDDEN);
		}
		communityAccessService.requirePermission(user.getId(), post.getCommunity().getId(), CommunityPermission.PIN_POSTS);
		post.setPinned(pinned);
		return withAuthorRole(PostDTO.of(postRepository.save(post)), user.getId());
	}

	@Transactional
	public void delete(AuthenticatedFirebaseUser firebaseUser, Integer postId) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Post post = findPost(postId);
		boolean isAuthor = post.getAuthor().getId().equals(user.getId());
		if (!isAuthor) {
			if (post.getCommunity() == null) {
				throw new ApiException(ErrorCode.POST_FORBIDDEN);
			}
			communityAccessService.requirePermission(user.getId(), post.getCommunity().getId(),
					CommunityPermission.REMOVE_CONTENT);
		}
		attachmentCleanupService.removeFilesOfPost(postId);
		postRepository.delete(post);
		if (!isAuthor) {
			// Chỉ báo cho tác giả khi người điều hành xóa bài; postId được để null vì bài đã bị xóa.
			notificationPublisher.publish(NotificationEvent.toUsers(NotificationKind.CONTENT_REMOVED, user.getId(),
					List.of(post.getAuthor().getId()), post.getCommunity().getId(), null, null));
		}
	}

	// Xác định route điều hướng của thông báo: chỉ bài trong cộng đồng có trang chi tiết; bài thảo luận puzzle dùng route riêng.
	@Transactional(readOnly = true)
	public PostDTO get(AuthenticatedFirebaseUser firebaseUser, Integer postId) {
		Post post = findPost(postId);
		if (post.getCommunity() == null || post.getParent() != null) {
			throw new ApiException(ErrorCode.POST_NOT_FOUND);
		}
		Integer communityId = post.getCommunity().getId();
		User user = requireReadable(firebaseUser, communityId);
		return withAuthorRoles(List.of(PostDTO.of(post)), communityId, user.getId()).get(0);
	}

	@Transactional(readOnly = true)
	public PostPageDTO listFeed(AuthenticatedFirebaseUser firebaseUser, Integer communityId, Integer before) {
		User user = requireReadable(firebaseUser, communityId);

		int beforeId = before == null ? Integer.MAX_VALUE : before;
		// Lấy dư một bài để xác định còn trang tiếp theo mà không cần chạy truy vấn đếm riêng.
		List<PostDTO> fetched = postRepository.findFeedPage(communityId, beforeId, PageRequest.of(0, PAGE_SIZE + 1));
		boolean hasMore = fetched.size() > PAGE_SIZE;
		List<PostDTO> page = hasMore ? fetched.subList(0, PAGE_SIZE) : fetched;

		Integer nextCursor = hasMore ? page.get(page.size() - 1).id() : null;
		return new PostPageDTO(withAuthorRoles(page, communityId, user.getId()), nextCursor);
	}

	@Transactional
	public PostDTO createForPuzzle(AuthenticatedFirebaseUser firebaseUser, Integer puzzleId, CreatePostRequest request) {
		User author = authenticationService.findCurrentUser(firebaseUser);
		Puzzle puzzle = findPuzzle(puzzleId);
		requirePuzzleReadable(author, puzzle);
		requirePuzzleDiscussionUnlocked(author, puzzleId);
		String content = requireContent(request.content());
		// Thảo luận trong puzzle không hỗ trợ mention người dùng hoặc vai trò.
		if (!Mentions.parse(content).isEmpty()) {
			throw new ApiException(ErrorCode.MENTION_NOT_SUPPORTED);
		}
		Post post = new Post(author, puzzle, validateTitle(request.title()), content);
		Post saved = postRepository.save(post);
		if (postTagService != null) {
			postTagService.syncPostTags(saved, content);
		}
		Integer communityId = puzzle.getCommunity() != null ? puzzle.getCommunity().getId() : null;
		return withAuthorRoles(List.of(PostDTO.of(saved)), communityId, author.getId()).get(0);
	}

	// Trang chi tiết một bài thảo luận puzzle (cùng điều kiện đọc như danh sách thảo luận).
	@Transactional(readOnly = true)
	public PostDTO getForPuzzle(AuthenticatedFirebaseUser firebaseUser, Integer puzzleId, Integer postId) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Puzzle puzzle = findPuzzle(puzzleId);
		requirePuzzleReadable(user, puzzle);
		requirePuzzleDiscussionUnlocked(user, puzzleId);
		Post post = findPost(postId);
		if (post.getPuzzle() == null || !post.getPuzzle().getId().equals(puzzleId)) {
			throw new ApiException(ErrorCode.POST_NOT_FOUND);
		}
		Integer communityId = puzzle.getCommunity() != null ? puzzle.getCommunity().getId() : null;
		return withAuthorRoles(List.of(PostDTO.of(post)), communityId, user.getId()).get(0);
	}

	@Transactional(readOnly = true)
	public PostPageDTO listForPuzzle(AuthenticatedFirebaseUser firebaseUser, Integer puzzleId, Integer before) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Puzzle puzzle = findPuzzle(puzzleId);
		requirePuzzleReadable(user, puzzle);
		requirePuzzleDiscussionUnlocked(user, puzzleId);

		int beforeId = before == null ? Integer.MAX_VALUE : before;
		// Lấy dư một bài để xác định còn trang sau hay không cho cuộn vô hạn.
		List<PostDTO> fetched = postRepository.findPuzzleDiscussions(puzzleId, beforeId,
				PageRequest.of(0, PAGE_SIZE + 1));
		boolean hasMore = fetched.size() > PAGE_SIZE;
		List<PostDTO> page = hasMore ? fetched.subList(0, PAGE_SIZE) : fetched;

		Integer nextCursor = hasMore ? page.get(page.size() - 1).id() : null;
		Integer communityId = puzzle.getCommunity() != null ? puzzle.getCommunity().getId() : null;
		return new PostPageDTO(withAuthorRoles(page, communityId, user.getId()), nextCursor);
	}

	@Transactional(readOnly = true)
	public List<PostDTO> listPinned(AuthenticatedFirebaseUser firebaseUser, Integer communityId) {
		User user = requireReadable(firebaseUser, communityId);
		return withAuthorRoles(postRepository.findPinned(communityId), communityId, user.getId());
	}

	@Transactional(readOnly = true)
	public PostPageDTO listForUser(AuthenticatedFirebaseUser firebaseUser, Integer userId, Integer before) {
		Integer viewerId = firebaseUser == null ? null : authenticationService.findCurrentUser(firebaseUser).getId();
		int beforeId = before == null ? Integer.MAX_VALUE : before;
		List<PostDTO> fetched = postRepository.findUserPosts(userId, beforeId, PageRequest.of(0, PAGE_SIZE + 1));
		boolean hasMore = fetched.size() > PAGE_SIZE;
		List<PostDTO> page = hasMore ? fetched.subList(0, PAGE_SIZE) : fetched;
		Integer nextCursor = hasMore ? page.get(page.size() - 1).id() : null;
		if (page.isEmpty()) {
			return new PostPageDTO(page, null);
		}
		List<Integer> postIds = page.stream().map(PostDTO::id).toList();
		Map<Integer, ReactionSummaryDTO> reactions = reactionService.summariesFor(postIds, viewerId);
		Map<Integer, List<String>> tagsByPost = postTagService != null
				? postTagService.tagsByPostIds(postIds)
				: Map.of();
		Map<Integer, Long> commentCounts = commentCountsFor(postIds);
		List<PostDTO> enriched = page.stream()
				.map(post -> post.withReaction(reactions.get(post.id()))
						.withTags(tagsFor(tagsByPost, post.id()))
						.withCommentCount(commentCounts.getOrDefault(post.id(), 0L)))
				.toList();
		return new PostPageDTO(enriched, nextCursor);
	}

	private User requireReadable(AuthenticatedFirebaseUser firebaseUser, Integer communityId) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityId);
		if (!community.isPublic()) {
			requireMembership(user, communityId);
		}
		return user;
	}

	// Gắn vai trò tác giả, reaction, tag, file và số comment cho cả trang bằng truy vấn batch theo từng loại.
	private List<PostDTO> withAuthorRoles(List<PostDTO> posts, Integer communityId, Integer viewerId) {
		if (posts.isEmpty()) {
			return posts;
		}
		Map<Integer, MemberRoleDTO> displayRoles = communityId != null
				? roleService.displayRolesByMemberOf(communityId)
				: Map.of();
		List<Integer> postIds = posts.stream().map(PostDTO::id).toList();
		Map<Integer, ReactionSummaryDTO> reactions = reactionService.summariesFor(postIds, viewerId);
		Map<Integer, List<Attachment>> attachmentsByPost = attachmentRepository.findByPostIdInOrderByIdAsc(postIds)
				.stream().collect(Collectors.groupingBy(Attachment::getPostId));
		Map<Integer, List<String>> tagsByPost = postTagService != null
				? postTagService.tagsByPostIds(postIds)
				: Map.of();
		// Gắn commentCount bằng batch query riêng để không làm thay đổi query PostDTO hiện có.
		Map<Integer, Long> commentCounts = commentCountsFor(postIds);
		return posts.stream()
				.map(post -> withAttachments(post, attachmentsByPost.getOrDefault(post.id(), List.of()))
						.withAuthorRole(displayRoles.get(post.author().userId()))
						.withReaction(reactions.get(post.id()))
						.withTags(tagsFor(tagsByPost, post.id()))
						.withCommentCount(commentCounts.getOrDefault(post.id(), 0L)))
				.toList();
	}

	private List<String> tagsFor(Map<Integer, List<String>> tagsByPost, Integer postId) {
		if (postId == null || tagsByPost.isEmpty()) {
			return List.of();
		}
		return tagsByPost.getOrDefault(postId, List.of());
	}

	// Đếm comment/reply cho nhiều post gốc cùng lúc (batch) để tránh N+1.
	private Map<Integer, Long> commentCountsFor(List<Integer> postIds) {
		if (postIds == null || postIds.isEmpty()) {
			return Map.of();
		}
		Map<Integer, Long> counts = new HashMap<>();
		for (Object[] row : postRepository.countCommentsByRootPostIds(postIds)) {
			counts.put(((Number) row[0]).intValue(), ((Number) row[1]).longValue());
		}
		return counts;
	}

	// Ảnh đi vào images (giữ dạng link), mọi loại còn lại đi vào files.
	private PostDTO withAttachments(PostDTO post, List<Attachment> attachments) {
		if (attachments.isEmpty()) {
			return post;
		}
		List<String> images = attachments.stream().filter(this::isImage).map(Attachment::getUrl).toList();
		List<AttachmentDTO> files = attachments.stream().filter(attachment -> !isImage(attachment))
				.map(AttachmentDTO::of).toList();
		return post.withAttachments(images, files);
	}

	private boolean isImage(Attachment attachment) {
		return attachment.getType() == AttachmentType.IMAGE;
	}

	private List<AttachmentRequest> requireValidAttachments(User author, Integer communityId,
			List<AttachmentRequest> attachments) {
		if (attachments == null || attachments.isEmpty()) {
			return List.of();
		}
		if (attachments.size() > MAXIMUM_ATTACHMENTS) {
			throw new ApiException(ErrorCode.ATTACHMENT_LIMIT_REACHED);
		}
		List<AttachmentRequest> validAttachments = new ArrayList<>();
		for (AttachmentRequest attachment : attachments) {
			if (attachment == null || !postAttachmentUploadService.isOwnUploadedUrl(author.getId(), attachment.url())
					|| attachment.size() <= 0) {
				throw new ApiException(ErrorCode.ATTACHMENT_INVALID);
			}
			postAttachmentUploadService.requireUploadedObject(attachment.url());
			// Chỉ thành viên cộng đồng có thể gửi file đính kèm; loại FILE cần quyền ATTACH_FILES.
			if (postAttachmentUploadService.typeOfUploadedUrl(attachment.url()) == AttachmentType.FILE) {
				communityAccessService.requirePermission(author.getId(), communityId,
						CommunityPermission.ATTACH_FILES);
			}
			validAttachments.add(attachment);
		}
		return validAttachments;
	}

	private Attachment toAttachment(Post post, AttachmentRequest request) {
		String name = request.name() == null ? "" : request.name().strip();
		if (name.isEmpty()) {
			name = "file";
		}
		if (name.length() > MAXIMUM_ATTACHMENT_NAME_LENGTH) {
			name = name.substring(0, MAXIMUM_ATTACHMENT_NAME_LENGTH);
		}
		return new Attachment(post.getId(), request.url(),
				postAttachmentUploadService.typeOfUploadedUrl(request.url()), name, request.size());
	}

	private PostDTO withAuthorRole(PostDTO post, Integer viewerId) {
		return withAuthorRoles(List.of(post), post.communityId(), viewerId).get(0);
	}

	private void requireMembership(User user, Integer communityId) {
		if (userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(user.getId(), communityId)) {
			return;
		}
		boolean isBanned = userCommunityRepository.findById(new UserCommunityId(user.getId(), communityId))
				.map(UserCommunity::isBanned).orElse(false);
		throw new ApiException(isBanned ? ErrorCode.USER_BANNED : ErrorCode.NOT_A_MEMBER);
	}

	// Chỉ trả bài gốc: comment/reply có API riêng nên sửa, ghim, xóa qua /api/posts/{id} phải báo không tìm thấy.
	private Post findPost(Integer postId) {
		Post post = postRepository.findById(postId)
				.orElseThrow(() -> new ApiException(ErrorCode.POST_NOT_FOUND));
		if (post.getParent() != null) {
			throw new ApiException(ErrorCode.POST_NOT_FOUND);
		}
		return post;
	}

	private void requireAuthor(Post post, User user) {
		if (!post.getAuthor().getId().equals(user.getId())) {
			throw new ApiException(ErrorCode.POST_FORBIDDEN);
		}
	}

	private String requireContent(String content) {
		String trimmedContent = content == null ? "" : content.strip();
		if (trimmedContent.isEmpty()) {
			throw new ApiException(ErrorCode.POST_CONTENT_EMPTY);
		}
		if (trimmedContent.length() > MAXIMUM_CONTENT_LENGTH) {
			throw new ApiException(ErrorCode.POST_CONTENT_TOO_LONG);
		}
		return trimmedContent;
	}

	private String validateTitle(String title) {
		// Tiêu đề là phần tùy chọn; chuỗi rỗng sau khi trim được lưu thành null.
		String trimmedTitle = title == null ? "" : title.strip();
		if (trimmedTitle.length() > MAXIMUM_TITLE_LENGTH) {
			throw new ApiException(ErrorCode.POST_TITLE_TOO_LONG);
		}
		return trimmedTitle.isEmpty() ? null : trimmedTitle;
	}

	private Community findActiveCommunity(Integer communityId) {
		Community community = communityRepository.findById(communityId)
				.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
		if (!community.isActive()) {
			// Thông báo cũ vẫn trỏ vào cộng đồng bị đóng băng; cộng đồng công khai báo rõ lý do, riêng tư vẫn giấu.
			throw new ApiException(community.isPublic() ? ErrorCode.COMMUNITY_BANNED : ErrorCode.COMMUNITY_NOT_FOUND);
		}
		return community;
	}

	private Puzzle findPuzzle(Integer puzzleId) {
		return puzzleRepository.findById(puzzleId)
				.orElseThrow(() -> new ApiException(ErrorCode.PUZZLE_NOT_FOUND));
	}

	private void requirePuzzleReadable(User user, Puzzle puzzle) {
		Community community = puzzle.getCommunity();
		if (community != null && !community.isPublic()) {
			requireMembership(user, community.getId());
		}
	}

	// Khoá thảo luận khi người dùng chưa có submission ACCEPTED cho puzzle; dùng chung dữ liệu Submission.
	private void requirePuzzleDiscussionUnlocked(User user, Integer puzzleId) {
		boolean solved = submissionRepository
				.findCardsByUserAndPuzzle(user.getId(), puzzleId)
				.stream()
				.anyMatch(submission -> submission.status() == SubmissionStatus.ACCEPTED);
		if (!solved) {
			throw new ApiException(ErrorCode.PUZZLE_DISCUSSION_LOCKED);
		}
	}
}
