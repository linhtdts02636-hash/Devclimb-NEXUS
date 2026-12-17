package com.devclimb.comment;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.notification.Mentions;
import com.devclimb.notification.NotificationEvent;
import com.devclimb.notification.NotificationKind;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.post.AuthorDTO;
import com.devclimb.post.Post;
import com.devclimb.post.PostRepository;
import com.devclimb.reaction.ReactionService;
import com.devclimb.reaction.ReactionSummaryDTO;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.role.MemberRoleDTO;
import com.devclimb.role.RoleService;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.submission.SubmissionStatus;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.user.User;

@Service
public class CommentService {

	private static final int DEFAULT_PAGE_SIZE = 20;
	private static final int MAX_PAGE_SIZE = 50;
	private static final int MAXIMUM_COMMENT_LENGTH = 5000;

	private final PostRepository postRepository;
	private final CommunityRepository communityRepository;
	private final UserCommunityRepository userCommunityRepository;
	private final AuthenticationService authenticationService;
	private final CommunityAccessService communityAccessService;
	private final RoleService roleService;
	private final ReactionService reactionService;
	private final AttachmentCleanupService attachmentCleanupService;
	private final NotificationPublisher notificationPublisher;
	private final SubmissionRepository submissionRepository;

	public CommentService(PostRepository postRepository, CommunityRepository communityRepository,
			UserCommunityRepository userCommunityRepository, AuthenticationService authenticationService,
			CommunityAccessService communityAccessService, RoleService roleService, ReactionService reactionService,
			AttachmentCleanupService attachmentCleanupService, NotificationPublisher notificationPublisher,
			SubmissionRepository submissionRepository) {
		this.postRepository = postRepository;
		this.communityRepository = communityRepository;
		this.userCommunityRepository = userCommunityRepository;
		this.authenticationService = authenticationService;
		this.communityAccessService = communityAccessService;
		this.roleService = roleService;
		this.reactionService = reactionService;
		this.attachmentCleanupService = attachmentCleanupService;
		this.notificationPublisher = notificationPublisher;
		this.submissionRepository = submissionRepository;
	}

	@Transactional
	public CommentDTO create(AuthenticatedFirebaseUser firebaseUser, Integer postId, CreateCommentRequest request) {
		// Luồng tạo comment/reply: xác thực -> tìm root post -> kiểm tra cộng đồng/puzzle
		// -> validate nội dung và mention -> lưu cây comment -> phát thông báo.
		User author = authenticationService.findCurrentUser(firebaseUser);
		Post rootPost = requireCommentableRootPost(postId);
		Community community = requireActiveCommunity(rootPost);
		requireCanComment(author, community);
		requirePuzzleDiscussionUnlocked(author, rootPost);

		String content = requireContent(request == null ? null : request.content());
		Mentions mentions = Mentions.parse(content);
		validateMentions(author, community.getId(), mentions);

		Post parent = rootPost;
		Integer parentCommentId = null;
		CommentDTO.ReplyToDTO replyTo = null;
		Integer requestParentId = request == null ? null : request.parentId();
		if (requestParentId != null) {
			// Reply vào một comment trong cùng post gốc (có thể là comment cấp 1 hoặc reply sâu hơn).
			parent = requireCommentInSameRoot(requestParentId, rootPost);
			parentCommentId = parent.getId();
			replyTo = new CommentDTO.ReplyToDTO(parent.getAuthor().getId(), parent.getAuthor().getName());
		}

		Post saved = postRepository.save(rootPost.getPuzzle() == null
				? Post.comment(author, community, parent, content)
				: Post.puzzleComment(author, rootPost, parent, content));
		// Thông báo sau khi lưu để người nhận chỉ thấy sự kiện khi giao dịch thành công.
		Post replyTarget = parentCommentId == null ? null : parent;
		publishNewCommentNotifications(author, rootPost, community.getId(), replyTarget, mentions);
		CommentDTO dto = new CommentDTO(saved.getId(), rootPost.getId(), parentCommentId, AuthorDTO.of(saved.getAuthor()),
				saved.getContent(), saved.getCreatedAt(), saved.getUpdatedAt(), ReactionSummaryDTO.empty(), 0, replyTo);
		return withAuthorRoles(List.of(dto), community.getId()).get(0);
	}

	@Transactional(readOnly = true)
	public CommentPageDTO listTopLevel(AuthenticatedFirebaseUser firebaseUser, Integer postId, Integer before,
			Integer limit) {
		User viewer = authenticationService.findCurrentUser(firebaseUser);
		Post rootPost = requireReadableRootPost(viewer, postId);

		int safeLimit = normalizeLimit(limit);
		int beforeId = before == null ? Integer.MAX_VALUE : before;
		// Lấy dư 1 phần tử để xác định nextCursor.
		List<Object[]> rows = postRepository.findTopLevelCommentRows(postId, beforeId, PageRequest.of(0, safeLimit + 1));
		boolean hasMore = rows.size() > safeLimit;
		List<Object[]> pageRows = hasMore ? rows.subList(0, safeLimit) : rows;

		List<CommentDTO> items = withCommentMeta(mapRowsToComments(pageRows, postId, true), communityIdOf(rootPost),
				viewer.getId());
		Integer nextCursor = hasMore && !items.isEmpty() ? items.get(items.size() - 1).id() : null;
		return new CommentPageDTO(items, nextCursor, null);
	}

	@Transactional(readOnly = true)
	public CommentPageDTO listReplies(AuthenticatedFirebaseUser firebaseUser, Integer commentId, Integer after,
			Integer limit) {
		User viewer = authenticationService.findCurrentUser(firebaseUser);
		Post parentComment = requireComment(commentId);
		Post rootPost = requireReadableRootPost(viewer, resolveRootPost(parentComment).getId());
		// Đảm bảo comment cha thực sự thuộc root post cộng đồng hợp lệ.
		requireCommentInSameRoot(commentId, rootPost);
		// UI comment dùng 2 lớp: chỉ lấy replies theo comment gốc cấp 1 (flatten toàn bộ con/cháu trong nhánh).
		if (parentComment.getParent() == null || !parentComment.getParent().getId().equals(rootPost.getId())) {
			throw new ApiException(ErrorCode.POST_NOT_FOUND);
		}

		int safeLimit = normalizeLimit(limit);
		Integer afterId = after == null || after <= 0 ? null : after;
		// Lấy dư 1 phần tử để xác định nextCursor cho "Show more".
		List<Object[]> rows = postRepository.findThreadReplyRows(commentId, afterId, PageRequest.of(0, safeLimit + 1));
		boolean hasMore = rows.size() > safeLimit;
		List<Object[]> pageRows = hasMore ? rows.subList(0, safeLimit) : rows;

		List<CommentDTO> items = withCommentMeta(mapRowsToComments(pageRows, rootPost.getId(), false),
				communityIdOf(rootPost), viewer.getId());
		Integer nextCursor = hasMore && !items.isEmpty() ? items.get(items.size() - 1).id() : null;
		// Trả thêm totalCount để frontend resync chính xác nút "Show more" sau delete cascade.
		int totalCount = directReplyCountsFor(List.of(commentId)).getOrDefault(commentId, 0);
		return new CommentPageDTO(items, nextCursor, totalCount);
	}

	@Transactional
	public CommentDTO update(AuthenticatedFirebaseUser firebaseUser, Integer commentId, UpdateCommentRequest request) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Post comment = requireComment(commentId);
		Post rootPost = requireCommentableRootPost(resolveRootPost(comment).getId());
		Community community = requireActiveCommunity(rootPost);
		requireCommentInSameRoot(commentId, rootPost);

		// Chỉ chủ comment mới được sửa.
		if (!comment.getAuthor().getId().equals(user.getId())) {
			throw new ApiException(ErrorCode.POST_FORBIDDEN);
		}
		requireCanComment(user, community);

		Mentions previousMentions = Mentions.parse(comment.getContent());
		String content = requireContent(request == null ? null : request.content());
		Mentions mentions = Mentions.parse(content);
		validateMentions(user, community.getId(), mentions);

		// Không đánh dấu chỉnh sửa nếu nội dung không đổi.
		if (!content.equals(comment.getContent())) {
			comment.updateCommentContent(content);
			comment = postRepository.save(comment);
			// Chỉ báo mention mới thêm khi sửa, tránh gửi lại thông báo cho người đã được nhắc trước đó.
			publishMentionNotifications(user, rootPost, community.getId(), mentions, previousMentions);
		}

		CommentDTO dto = toCommentDTO(comment, rootPost.getId(), resolveReplyTo(comment, rootPost));
		return withCommentMeta(List.of(dto), community.getId(), user.getId()).get(0);
	}

	@Transactional
	public void delete(AuthenticatedFirebaseUser firebaseUser, Integer commentId) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Post comment = requireComment(commentId);
		Post rootPost = requireCommentableRootPost(resolveRootPost(comment).getId());
		Community community = requireActiveCommunity(rootPost);
		requireCommentInSameRoot(commentId, rootPost);

		boolean isAuthor = comment.getAuthor().getId().equals(user.getId());
		// Admin nền tảng được xóa comment người khác trong thảo luận puzzle (bài cộng đồng giữ nguyên rule cũ).
		boolean isPlatformAdminOnPuzzle = user.isAdmin() && rootPost.getPuzzle() != null;
		if (!isAuthor && !isPlatformAdminOnPuzzle) {
			// Moderator có quyền REMOVE_CONTENT trong cộng đồng được xóa comment người khác.
			communityAccessService.requirePermission(user.getId(), community.getId(),
					CommunityPermission.REMOVE_CONTENT);
		} else if (isAuthor) {
			// Chủ comment không cần là thành viên, nhưng người bị ban khỏi cộng đồng thì không được xóa.
			requireCanComment(user, community);
		}

		List<Integer> subtreeIds = postRepository.findCommentSubtreeIds(commentId);
		if (subtreeIds.isEmpty()) {
			throw new ApiException(ErrorCode.POST_NOT_FOUND);
		}

		// Xóa cascade cả nhánh: dọn file đính kèm (nếu có dữ liệu cũ) rồi xóa bản ghi comment.
		// Dùng xóa theo từng id để tận dụng orphanRemoval/logic hiện có an toàn hơn cho entity Post.
		Set<Integer> subtreeIdSet = new HashSet<>(subtreeIds);
		// Đảm bảo comment gốc nằm trong subtree hợp lệ.
		if (!subtreeIdSet.contains(commentId)) {
			throw new ApiException(ErrorCode.POST_NOT_FOUND);
		}

		// Xóa theo thứ tự id giảm dần để ưu tiên node con trước node cha (giảm rủi ro ràng buộc tự tham chiếu).
		List<Integer> orderedIds = new ArrayList<>(subtreeIdSet);
		orderedIds.sort((a, b) -> Integer.compare(b, a));
		for (Integer id : orderedIds) {
			attachmentCleanupService.removeFilesOfPost(id);
		}
		postRepository.deleteAllByIdInBatch(orderedIds);

		if (!isAuthor) {
			// Giữ hành vi tương tự post: chỉ báo khi moderator xóa nội dung của người khác.
			notificationPublisher.publish(NotificationEvent.toUsers(NotificationKind.CONTENT_REMOVED, user.getId(),
					List.of(comment.getAuthor().getId()), community.getId(), null, null));
		}
	}

	private List<CommentDTO> mapRowsToComments(List<Object[]> rows, Integer rootPostId, boolean topLevel) {
		List<CommentDTO> items = new ArrayList<>();
		for (Object[] row : rows) {
			Integer id = ((Number) row[0]).intValue();
			Integer parentId = row[1] == null ? null : ((Number) row[1]).intValue();
			Integer authorId = row[2] == null ? null : ((Number) row[2]).intValue();
			String authorName = (String) row[3];
			String authorImageUrl = (String) row[4];
			String content = (String) row[5];
			java.time.Instant createdAt = (java.time.Instant) row[6];
			java.time.Instant updatedAt = (java.time.Instant) row[7];

			CommentDTO.ReplyToDTO replyTo = null;
			// Với reply thì lấy tác giả của comment cha để hiển thị "Replying to @name".
			if (!topLevel) {
				Integer replyToUserId = row[8] == null ? null : ((Number) row[8]).intValue();
				String replyToName = (String) row[9];
				if (replyToUserId != null || (replyToName != null && !replyToName.isBlank())) {
					replyTo = new CommentDTO.ReplyToDTO(replyToUserId, replyToName);
				}
			} else {
				// Top-level comment: parent thực tế trong DB là root post, nhưng API trả parentId = null.
				parentId = null;
			}

			AuthorDTO author = new AuthorDTO(authorId, authorName, authorImageUrl);
			items.add(new CommentDTO(id, rootPostId, parentId, author, content, createdAt, updatedAt,
					ReactionSummaryDTO.empty(), 0, replyTo));
		}
		return items;
	}

	// Gắn role, reaction, directReplyCount theo batch để tránh N+1.
	private List<CommentDTO> withCommentMeta(List<CommentDTO> items, Integer communityId, Integer viewerId) {
		if (items.isEmpty()) {
			return items;
		}
		List<Integer> commentIds = items.stream().map(CommentDTO::id).toList();
		Map<Integer, ReactionSummaryDTO> reactions = reactionService.summariesFor(commentIds, viewerId);
		Map<Integer, Integer> directReplyCounts = directReplyCountsFor(commentIds);
		Map<Integer, MemberRoleDTO> roles = roleService.displayRolesByMemberOf(communityId);

		List<CommentDTO> enriched = new ArrayList<>(items.size());
		for (CommentDTO item : items) {
			MemberRoleDTO role = item.author() == null ? null : roles.get(item.author().userId());
			enriched.add(item.withAuthorRole(role)
					.withReaction(reactions.get(item.id()))
					.withDirectReplyCount(directReplyCounts.getOrDefault(item.id(), 0)));
		}
		return enriched;
	}

	private List<CommentDTO> withAuthorRoles(List<CommentDTO> items, Integer communityId) {
		if (items.isEmpty()) {
			return items;
		}
		Map<Integer, MemberRoleDTO> roles = roleService.displayRolesByMemberOf(communityId);
		List<CommentDTO> enriched = new ArrayList<>(items.size());
		for (CommentDTO item : items) {
			MemberRoleDTO role = item.author() == null ? null : roles.get(item.author().userId());
			enriched.add(item.withAuthorRole(role));
		}
		return enriched;
	}

	private Map<Integer, Integer> directReplyCountsFor(List<Integer> parentIds) {
		if (parentIds == null || parentIds.isEmpty()) {
			return Map.of();
		}
		Map<Integer, Integer> counts = new HashMap<>();
		// Đếm tổng số reply (mọi cấp) trong thread của từng comment gốc để UI 2 lớp hiển thị "Show more".
		for (Object[] row : postRepository.countThreadRepliesByRootCommentIds(parentIds)) {
			counts.put(((Number) row[0]).intValue(), ((Number) row[1]).intValue());
		}
		return counts;
	}

	private CommentDTO toCommentDTO(Post comment, Integer rootPostId, CommentDTO.ReplyToDTO replyTo) {
		Integer parentId = comment.getParent() == null ? null : comment.getParent().getId();
		// Nếu parent là root post thì đây là comment cấp 1 -> parentId trả về null.
		if (parentId != null && parentId.equals(rootPostId)) {
			parentId = null;
		}
		return new CommentDTO(comment.getId(), rootPostId, parentId, AuthorDTO.of(comment.getAuthor()),
				comment.getContent(), comment.getCreatedAt(), comment.getUpdatedAt(), ReactionSummaryDTO.empty(), 0,
				replyTo);
	}

	private CommentDTO.ReplyToDTO resolveReplyTo(Post comment, Post rootPost) {
		Post parent = comment.getParent();
		if (parent == null || parent.getId().equals(rootPost.getId())) {
			return null;
		}
		return new CommentDTO.ReplyToDTO(parent.getAuthor().getId(), parent.getAuthor().getName());
	}

	private Post requireReadableRootPost(User viewer, Integer postId) {
		Post rootPost = requireCommentableRootPost(postId);
		Community community = requireActiveCommunity(rootPost);
		if (!community.isPublic()) {
			requireMembership(viewer, community.getId());
		}
		requirePuzzleDiscussionUnlocked(viewer, rootPost);
		return rootPost;
	}

	private Post requireCommentableRootPost(Integer postId) {
		Post post = postRepository.findById(postId)
				.orElseThrow(() -> new ApiException(ErrorCode.POST_NOT_FOUND));
		// Comment áp dụng cho bài post gốc trong cộng đồng và bài thảo luận của puzzle (puzzle luôn thuộc một cộng đồng).
		if (post.getParent() != null || (post.getCommunity() == null && post.getPuzzle() == null)) {
			throw new ApiException(ErrorCode.POST_NOT_FOUND);
		}
		return post;
	}

	private Post requireComment(Integer commentId) {
		Post comment = postRepository.findById(commentId)
				.orElseThrow(() -> new ApiException(ErrorCode.POST_NOT_FOUND));
		if (comment.getParent() == null || (comment.getCommunity() == null && comment.getPuzzle() == null)) {
			throw new ApiException(ErrorCode.POST_NOT_FOUND);
		}
		return comment;
	}

	private Post requireCommentInSameRoot(Integer commentId, Post rootPost) {
		Post comment = requireComment(commentId);
		Post resolvedRoot = resolveRootPost(comment);
		if (!resolvedRoot.getId().equals(rootPost.getId())
				|| !Objects.equals(communityIdOf(comment), communityIdOf(rootPost))
				|| !Objects.equals(puzzleIdOf(comment), puzzleIdOf(rootPost))) {
			throw new ApiException(ErrorCode.POST_NOT_FOUND);
		}
		return comment;
	}

	// Bài thảo luận puzzle không có comm_id riêng nên lấy cộng đồng của puzzle (puzzle luôn thuộc một cộng đồng).
	private static Integer communityIdOf(Post post) {
		if (post.getPuzzle() != null && post.getCommunity() == null) {
			return post.getPuzzle().getCommunity().getId();
		}
		return post.getCommunity() == null ? null : post.getCommunity().getId();
	}

	private static Integer puzzleIdOf(Post post) {
		return post.getPuzzle() == null ? null : post.getPuzzle().getId();
	}

	// Thảo luận puzzle chỉ mở cho người đã có bài nộp ACCEPTED, cả đọc lẫn viết comment.
	private void requirePuzzleDiscussionUnlocked(User user, Post rootPost) {
		if (rootPost.getPuzzle() == null) {
			return;
		}
		boolean solved = submissionRepository.findCardsByUserAndPuzzle(user.getId(), rootPost.getPuzzle().getId())
				.stream().anyMatch(submission -> submission.status() == SubmissionStatus.ACCEPTED);
		if (!solved) {
			throw new ApiException(ErrorCode.PUZZLE_DISCUSSION_LOCKED);
		}
	}

	// Thông báo của comment trong thảo luận puzzle phải dẫn tới trang thảo luận, không phải trang bài cộng đồng.
	private void publish(NotificationEvent event, Post rootPost) {
		notificationPublisher.publish(rootPost.getPuzzle() == null ? event : event.withPuzzle(puzzleIdOf(rootPost)));
	}

	private Post resolveRootPost(Post post) {
		Post current = post;
		int guard = 0;
		while (current.getParent() != null) {
			current = current.getParent();
			guard++;
			// Chặn vòng lặp dữ liệu lỗi để tránh loop vô hạn.
			if (guard > 200) {
				throw new ApiException(ErrorCode.POST_NOT_FOUND);
			}
		}
		return current;
	}

	private Community requireActiveCommunity(Post rootPost) {
		Integer communityId = communityIdOf(rootPost);
		return communityRepository.findById(communityId)
				.filter(Community::isActive)
				.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
	}

	// Ai cũng được bình luận ở cộng đồng công khai mà không cần là thành viên; người bị ban khỏi cộng đồng thì bị chặn,
	// cộng đồng riêng tư vẫn chỉ dành cho thành viên.
	private void requireCanComment(User user, Community community) {
		boolean isBanned = userCommunityRepository.findById(new UserCommunityId(user.getId(), community.getId()))
				.map(UserCommunity::isBanned).orElse(false);
		if (isBanned) {
			throw new ApiException(ErrorCode.USER_BANNED);
		}
		if (!community.isPublic()) {
			requireMembership(user, community.getId());
		}
	}

	private void requireMembership(User user, Integer communityId) {
		if (userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(user.getId(), communityId)) {
			return;
		}
		boolean isBanned = userCommunityRepository.findById(new UserCommunityId(user.getId(), communityId))
				.map(UserCommunity::isBanned).orElse(false);
		throw new ApiException(isBanned ? ErrorCode.USER_BANNED : ErrorCode.NOT_A_MEMBER);
	}

	private String requireContent(String content) {
		String trimmed = content == null ? "" : content.strip();
		if (trimmed.isEmpty()) {
			throw new ApiException(ErrorCode.POST_CONTENT_EMPTY);
		}
		if (trimmed.length() > MAXIMUM_COMMENT_LENGTH) {
			throw new ApiException(ErrorCode.COMMENT_CONTENT_TOO_LONG);
		}
		return trimmed;
	}

	// Tái dùng rule mention của post cho comment trong cùng community.
	private void validateMentions(User author, Integer communityId, Mentions mentions) {
		if (mentions.isEmpty()) {
			return;
		}
		if (mentions.userIds().size() > Mentions.MAXIMUM_USER_MENTIONS) {
			throw new ApiException(ErrorCode.MENTION_TARGET_INVALID);
		}
		// Người không phải thành viên vẫn comment được nhưng không được nhắc tên ai.
		if (!userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(author.getId(), communityId)) {
			throw new ApiException(ErrorCode.MENTION_NOT_ALLOWED);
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

	// Thông báo khi tạo comment/reply: người được mention và tác giả comment cha.
	private void publishNewCommentNotifications(User author, Post rootPost, Integer communityId, Post replyTarget,
			Mentions mentions) {
		publishMentionNotifications(author, rootPost, communityId, mentions, null);
		// @everyone đã phủ toàn bộ thành viên nên không cần báo riêng cho tác giả comment cha.
		if (mentions.everyone() || replyTarget == null) {
			return;
		}
		Integer parentAuthorId = replyTarget.getAuthor().getId();
		boolean isOwnComment = parentAuthorId.equals(author.getId());
		boolean alreadyMentioned = mentions.userIds().contains(parentAuthorId);
		if (!isOwnComment && !alreadyMentioned) {
			publish(NotificationEvent.toUsers(NotificationKind.COMMENT_REPLY, author.getId(),
					List.of(parentAuthorId), communityId, rootPost.getId(), null), rootPost);
		}
	}

	// Phát thông báo mention; previousMentions = null nghĩa là comment mới nên mọi mention đều là mới.
	private void publishMentionNotifications(User author, Post rootPost, Integer communityId, Mentions mentions,
			Mentions previousMentions) {
		if (mentions.everyone()) {
			boolean alreadyPublished = previousMentions != null && previousMentions.everyone();
			if (!alreadyPublished) {
				publish(NotificationEvent.mention(NotificationKind.MENTION_EVERYONE, author.getId(), List.of(), true,
						List.of(), List.of(), communityId, rootPost.getId()), rootPost);
			}
			return;
		}

		List<Integer> previousUserIds = previousMentions == null ? List.of() : previousMentions.userIdList();
		List<Integer> newUserIds = idsAddedIn(mentions.userIdList(), previousUserIds);
		if (!newUserIds.isEmpty()) {
			publish(NotificationEvent.mention(NotificationKind.COMMENT_MENTION, author.getId(), newUserIds, false,
					List.of(), List.of(), communityId, rootPost.getId()), rootPost);
		}

		List<Integer> previousRoleIds = previousMentions == null ? List.of() : previousMentions.roleIdList();
		List<Integer> newRoleIds = idsAddedIn(mentions.roleIdList(), previousRoleIds);
		if (!newRoleIds.isEmpty()) {
			publish(NotificationEvent.mention(NotificationKind.MENTION_ROLE, author.getId(), List.of(), false,
					newRoleIds, mentions.userIdList(), communityId, rootPost.getId()), rootPost);
		}
	}

	// Giữ thứ tự xuất hiện trong nội dung và loại bỏ id đã được thông báo trước đó.
	private static List<Integer> idsAddedIn(List<Integer> ids, List<Integer> previousIds) {
		return ids.stream().filter(id -> !previousIds.contains(id)).toList();
	}

	private int normalizeLimit(Integer limit) {
		if (limit == null || limit <= 0) {
			return DEFAULT_PAGE_SIZE;
		}
		return Math.min(limit, MAX_PAGE_SIZE);
	}
}
