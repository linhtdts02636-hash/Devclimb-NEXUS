package com.devclimb.reaction;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.post.Post;
import com.devclimb.post.PostRepository;
import com.devclimb.user.User;

@Service
public class ReactionService {

	private final ReactionRepository reactionRepository;
	private final PostRepository postRepository;
	private final AuthenticationService authenticationService;

	public ReactionService(ReactionRepository reactionRepository, PostRepository postRepository,
			AuthenticationService authenticationService) {
		this.reactionRepository = reactionRepository;
		this.postRepository = postRepository;
		this.authenticationService = authenticationService;
	}

	@Transactional
	public ReactionSummaryDTO setReaction(AuthenticatedFirebaseUser firebaseUser, Integer postId,
			SetReactionRequest request) {
		// Mỗi user chỉ có một reaction cho một post/comment; upsert làm thay thế reaction cũ
		// thay vì tạo thêm bản ghi trùng.
		User user = authenticationService.findCurrentUser(firebaseUser);
		ReactionType type = request == null ? null : request.type();
		if (type == null) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}

		requireReactablePost(postId);
		reactionRepository.upsert(postId, user.getId(), type.name());
		return summaryFor(postId, user.getId());
	}

	@Transactional
	public ReactionSummaryDTO removeReaction(AuthenticatedFirebaseUser firebaseUser, Integer postId) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		requireReactablePost(postId);
		// XoA� idempotent: khA'ng cA3 reaction thA� v���n tr��� v��? summary bA�nh th����?ng.
		reactionRepository.deleteByPostAndUser(postId, user.getId());
		return summaryFor(postId, user.getId());
	}

	@Transactional(readOnly = true)
	public ReactionSummaryDTO summaryFor(Integer postId, Integer userId) {
		return summariesFor(List.of(postId), userId).getOrDefault(postId, ReactionSummaryDTO.empty());
	}

	@Transactional(readOnly = true)
	public Map<Integer, ReactionSummaryDTO> summariesFor(Collection<Integer> postIds, Integer userId) {
		if (postIds == null || postIds.isEmpty()) {
			return Map.of();
		}

		Map<Integer, ReactionCount> counts = reactionRepository.countByPostIds(postIds).stream()
				.collect(Collectors.toMap(row -> ((Number) row[0]).intValue(), row -> new ReactionCount(
						((Number) row[0]).intValue(),
						row[1] == null ? 0L : ((Number) row[1]).longValue(),
						row[2] == null ? 0L : ((Number) row[2]).longValue())));
		Map<Integer, ReactionType> myReactions = userId == null ? Map.of()
				: reactionRepository.findByUserIdAndPostIds(userId, postIds).stream()
						.collect(Collectors.toMap(reaction -> reaction.getId().postId(), Reaction::getType));

		return postIds.stream().distinct().collect(Collectors.toMap(Function.identity(), postId -> {
			ReactionCount count = counts.get(postId);
			long upvotes = count == null || count.upvotes() == null ? 0 : count.upvotes();
			long downvotes = count == null || count.downvotes() == null ? 0 : count.downvotes();
			return new ReactionSummaryDTO(upvotes, downvotes, myReactions.get(postId));
		}));
	}

	// Cho phép reaction cho:
	// - Post gốc trong cộng đồng (hành vi cũ, vẫn giữ nguyên)
	// - Comment/reply thuộc cây comment của post gốc cộng đồng (Phase 2)
	// Chặn các case không hợp lệ như puzzle post/comment, dữ liệu orphan, hoặc parent không thuộc cùng community.
	private static boolean sameId(Integer first, Integer second) {
		return java.util.Objects.equals(first, second);
	}

	private void requireReactablePost(Integer postId) {
		Post post = postRepository.findById(postId)
				.orElseThrow(() -> new ApiException(ErrorCode.POST_NOT_FOUND));

		// Post gốc cộng đồng: hợp lệ (giữ hành vi cũ).
		if (post.getParent() == null) {
			if (post.getCommunity() == null || post.getPuzzle() != null) {
				throw new ApiException(ErrorCode.POST_NOT_FOUND);
			}
			return;
		}

		// Comment/reply: phải nằm trong cùng một cây với post gốc (cộng đồng hoặc thảo luận puzzle).
		Post root = resolveRootPost(post);
		boolean validCommentTree = root.getParent() == null
				&& (root.getCommunity() != null || root.getPuzzle() != null)
				&& sameId(post.getCommunity() == null ? null : post.getCommunity().getId(),
						root.getCommunity() == null ? null : root.getCommunity().getId())
				&& sameId(post.getPuzzle() == null ? null : post.getPuzzle().getId(),
						root.getPuzzle() == null ? null : root.getPuzzle().getId());
		if (!validCommentTree) {
			throw new ApiException(ErrorCode.POST_NOT_FOUND);
		}
	}

	// Đi ngược lên parent để tìm root post. Có chặn vòng lặp để tránh treo nếu dữ liệu bị lỗi.
	private Post resolveRootPost(Post post) {
		Post current = post;
		int guard = 0;
		while (current.getParent() != null) {
			current = current.getParent();
			guard++;
			if (guard > 200) {
				throw new ApiException(ErrorCode.POST_NOT_FOUND);
			}
		}
		return current;
	}
}
