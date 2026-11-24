package com.devclimb.post;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.attachment.Attachment;
import com.devclimb.attachment.AttachmentDTO;
import com.devclimb.attachment.AttachmentRepository;
import com.devclimb.attachment.AttachmentRequest;
import com.devclimb.attachment.AttachmentType;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.reaction.ReactionService;
import com.devclimb.reaction.ReactionSummaryDTO;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.role.MemberRoleDTO;
import com.devclimb.role.RoleService;
import com.devclimb.upload.PostAttachmentUploadService;
import com.devclimb.user.User;

@Service
public class PostService {

	private static final int MAXIMUM_TITLE_LENGTH = 255;
	private static final int PAGE_SIZE = 20;
	private static final int MAXIMUM_ATTACHMENTS = 10;
	private static final int MAXIMUM_ATTACHMENT_NAME_LENGTH = 255;
	private static final int MAXIMUM_CONTENT_TYPE_LENGTH = 100;

	private final PostRepository postRepository;
	private final CommunityRepository communityRepository;
	private final UserCommunityRepository userCommunityRepository;
	private final AuthenticationService authenticationService;
	private final CommunityAccessService communityAccessService;
	private final RoleService roleService;
	private final ReactionService reactionService;
	private final AttachmentRepository attachmentRepository;
	private final PostAttachmentUploadService postAttachmentUploadService;

	public PostService(PostRepository postRepository, CommunityRepository communityRepository,
			UserCommunityRepository userCommunityRepository, AuthenticationService authenticationService,
			CommunityAccessService communityAccessService, RoleService roleService,
			ReactionService reactionService, AttachmentRepository attachmentRepository,
			PostAttachmentUploadService postAttachmentUploadService) {
		this.postRepository = postRepository;
		this.communityRepository = communityRepository;
		this.userCommunityRepository = userCommunityRepository;
		this.authenticationService = authenticationService;
		this.communityAccessService = communityAccessService;
		this.roleService = roleService;
		this.reactionService = reactionService;
		this.attachmentRepository = attachmentRepository;
		this.postAttachmentUploadService = postAttachmentUploadService;
	}

	@Transactional
	public PostDTO create(AuthenticatedFirebaseUser firebaseUser, Integer communityId, CreatePostRequest request) {
		User author = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityId);
		requireMembership(author, communityId);
		String title = validateTitle(request.title());
		String content = requireContent(request.content());
		// Kiểm tra mọi file đính kèm trước khi lưu bài, để bài không bị lưu dở nếu một file bị từ chối.
		List<AttachmentRequest> attachmentRequests = requireValidAttachments(author, communityId,
				request.attachments());

		Post saved = postRepository.save(new Post(author, community, title, content));
		attachmentRepository.saveAll(attachmentRequests.stream()
				.map(attachment -> toAttachment(saved, attachment)).toList());
		return withAuthorRole(PostDTO.of(saved), author.getId());
	}

	@Transactional
	public PostDTO update(AuthenticatedFirebaseUser firebaseUser, Integer postId, UpdatePostRequest request) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Post post = findPost(postId);
		requireAuthor(post, user);

		String trimmedContent = requireContent(request.content());
		String trimmedTitle = validateTitle(request.title());

		// Không đánh dấu "đã chỉnh sửa" nếu nội dung gửi lên không thay đổi.
		if (Objects.equals(post.getTitle(), trimmedTitle)
				&& Objects.equals(post.getContent(), trimmedContent)) {
			return withAuthorRole(PostDTO.of(post), user.getId());
		}

		post.update(trimmedTitle, trimmedContent);
		return withAuthorRole(PostDTO.of(postRepository.save(post)), user.getId());
	}

	@Transactional
	public PostDTO setPinned(AuthenticatedFirebaseUser firebaseUser, Integer postId, boolean pinned) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Post post = findPost(postId);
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
			communityAccessService.requirePermission(user.getId(), post.getCommunity().getId(),
					CommunityPermission.REMOVE_CONTENT);
		}
		postRepository.delete(post);
	}

	@Transactional(readOnly = true)
	public PostPageDTO listFeed(AuthenticatedFirebaseUser firebaseUser, Integer communityId, Integer before) {
		User user = requireReadable(firebaseUser, communityId);

		int beforeId = before == null ? Integer.MAX_VALUE : before;
		// Lấy dư một bài để biết còn trang sau hay không mà không cần đếm.
		List<PostDTO> fetched = postRepository.findFeedPage(communityId, beforeId, PageRequest.of(0, PAGE_SIZE + 1));
		boolean hasMore = fetched.size() > PAGE_SIZE;
		List<PostDTO> page = hasMore ? fetched.subList(0, PAGE_SIZE) : fetched;

		Integer nextCursor = hasMore ? page.get(page.size() - 1).id() : null;
		return new PostPageDTO(withAuthorRoles(page, communityId, user.getId()), nextCursor);
	}

	@Transactional(readOnly = true)
	public List<PostDTO> listPinned(AuthenticatedFirebaseUser firebaseUser, Integer communityId) {
		User user = requireReadable(firebaseUser, communityId);
		return withAuthorRoles(postRepository.findPinned(communityId), communityId, user.getId());
	}

	private User requireReadable(AuthenticatedFirebaseUser firebaseUser, Integer communityId) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityId);
		if (!community.isPublic()) {
			requireMembership(user, communityId);
		}
		return user;
	}

	// Gắn vai trò tác giả và reaction cho cả trang chỉ bằng một lượt truy vấn mỗi loại, không truy vấn từng bài.
	private List<PostDTO> withAuthorRoles(List<PostDTO> posts, Integer communityId, Integer viewerId) {
		if (posts.isEmpty()) {
			return posts;
		}
		Map<Integer, MemberRoleDTO> displayRoles = roleService.displayRolesByMemberOf(communityId);
		List<Integer> postIds = posts.stream().map(PostDTO::id).toList();
		Map<Integer, ReactionSummaryDTO> reactions = reactionService.summariesFor(postIds, viewerId);
		Map<Integer, List<Attachment>> attachmentsByPost = attachmentRepository.findByPostIdInOrderByIdAsc(postIds)
				.stream().collect(Collectors.groupingBy(Attachment::getPostId));
		return posts.stream()
				.map(post -> withAttachments(post, attachmentsByPost.getOrDefault(post.id(), List.of()))
						.withAuthorRole(displayRoles.get(post.author().userId()))
						.withReaction(reactions.get(post.id())))
				.toList();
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
		return attachment.getType() == AttachmentType.IMAGE || attachment.getType() == AttachmentType.GIF;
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
			// Ảnh ai là thành viên cũng đăng được; file không phải ảnh cần quyền ATTACH_FILES.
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
		String contentType = request.contentType() == null ? "" : request.contentType().strip();
		if (contentType.isEmpty()) {
			contentType = "application/octet-stream";
		}
		if (contentType.length() > MAXIMUM_CONTENT_TYPE_LENGTH) {
			contentType = contentType.substring(0, MAXIMUM_CONTENT_TYPE_LENGTH);
		}
		return new Attachment(post.getId(), request.url(),
				postAttachmentUploadService.typeOfUploadedUrl(request.url()), name, request.size(), contentType);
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

	private Post findPost(Integer postId) {
		return postRepository.findById(postId)
				.orElseThrow(() -> new ApiException(ErrorCode.POST_NOT_FOUND));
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
		return trimmedContent;
	}

	private String validateTitle(String title) {
		// Tiêu đề là phần bổ sung, không bắt buộc; tiêu đề rỗng được lưu thành null.
		String trimmedTitle = title == null ? "" : title.strip();
		if (trimmedTitle.length() > MAXIMUM_TITLE_LENGTH) {
			throw new ApiException(ErrorCode.POST_TITLE_TOO_LONG);
		}
		return trimmedTitle.isEmpty() ? null : trimmedTitle;
	}

	private Community findActiveCommunity(Integer communityId) {
		return communityRepository.findById(communityId)
				.filter(Community::isActive)
				.orElseThrow(() -> new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));
	}
}
