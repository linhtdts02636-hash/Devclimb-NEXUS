package com.devclimb.post;

import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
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
import com.devclimb.user.User;

@Service
public class PostService {

	private static final int MAXIMUM_TITLE_LENGTH = 255;
	private static final int PAGE_SIZE = 20;

	private final PostRepository postRepository;
	private final CommunityRepository communityRepository;
	private final UserCommunityRepository userCommunityRepository;
	private final PuzzleRepository puzzleRepository;
	private final SubmissionRepository submissionRepository;
	private final AuthenticationService authenticationService;
	private final CommunityAccessService communityAccessService;
	private final RoleService roleService;
	private final ReactionService reactionService;

	public PostService(PostRepository postRepository, CommunityRepository communityRepository,
			UserCommunityRepository userCommunityRepository, PuzzleRepository puzzleRepository,
			SubmissionRepository submissionRepository, AuthenticationService authenticationService,
			CommunityAccessService communityAccessService, RoleService roleService,
			ReactionService reactionService) {
		this.postRepository = postRepository;
		this.communityRepository = communityRepository;
		this.userCommunityRepository = userCommunityRepository;
		this.puzzleRepository = puzzleRepository;
		this.submissionRepository = submissionRepository;
		this.authenticationService = authenticationService;
		this.communityAccessService = communityAccessService;
		this.roleService = roleService;
		this.reactionService = reactionService;
	}

	@Transactional
	public PostDTO create(AuthenticatedFirebaseUser firebaseUser, Integer communityId, CreatePostRequest request) {
		User author = authenticationService.findCurrentUser(firebaseUser);
		Community community = findActiveCommunity(communityId);
		requireMembership(author, communityId);
		Post post = new Post(author, community, validateTitle(request.title()), requireContent(request.content()));
		return withAuthorRole(PostDTO.of(postRepository.save(post)), author.getId());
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

	@Transactional
	public PostDTO createForPuzzle(AuthenticatedFirebaseUser firebaseUser, Integer puzzleId, CreatePostRequest request) {
		User author = authenticationService.findCurrentUser(firebaseUser);
		Puzzle puzzle = findPuzzle(puzzleId);
		requirePuzzleReadable(author, puzzle);
		requirePuzzleDiscussionUnlocked(author, puzzleId);
		Post post = new Post(author, puzzle, validateTitle(request.title()), requireContent(request.content()));
		Integer communityId = puzzle.getCommunity() != null ? puzzle.getCommunity().getId() : null;
		return withAuthorRoles(List.of(PostDTO.of(postRepository.save(post))), communityId, author.getId()).get(0);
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
		Map<Integer, ReactionSummaryDTO> reactions = reactionService.summariesFor(
				page.stream().map(PostDTO::id).toList(), viewerId);
		List<PostDTO> enriched = page.stream()
				.map(post -> post.withReaction(reactions.get(post.id())))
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

	// Gắn vai trò tác giả (nếu bài thuộc cộng đồng) và reaction cho cả trang chỉ bằng một lượt truy vấn mỗi loại.
	private List<PostDTO> withAuthorRoles(List<PostDTO> posts, Integer communityId, Integer viewerId) {
		if (posts.isEmpty()) {
			return posts;
		}
		Map<Integer, MemberRoleDTO> displayRoles = communityId != null
				? roleService.displayRolesByMemberOf(communityId)
				: Map.of();
		Map<Integer, ReactionSummaryDTO> reactions = reactionService.summariesFor(posts.stream().map(PostDTO::id).toList(), viewerId);
		return posts.stream()
				.map(post -> post.withAuthorRole(displayRoles.get(post.author().userId()))
						.withReaction(reactions.get(post.id())))
				.toList();
	}

	private PostDTO withAuthorRole(PostDTO post, Integer viewerId) {
		return withAuthorRoles(List.of(post), post.communityId(), viewerId).get(0);
	}

	private void requireMembership(User user, Integer communityId) {
		if (!userCommunityRepository.existsById(new UserCommunityId(user.getId(), communityId))) {
			throw new ApiException(ErrorCode.NOT_A_MEMBER);
		}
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

	// Khoá thảo luận khi người dùng chưa có bài nộp ACCEPTED cho puzzle này; dùng chung truy vấn với tab Submissions.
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
