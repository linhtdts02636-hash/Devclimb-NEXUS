package com.devclimb.home;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.CommunityDTO;
import com.devclimb.community.CommunityRepository;
import com.devclimb.post.PostDTO;
import com.devclimb.post.PostRepository;
import com.devclimb.posttag.PostTagService;
import com.devclimb.reaction.ReactionService;
import com.devclimb.reaction.ReactionSummaryDTO;
import com.devclimb.upload.Attachment;
import com.devclimb.upload.AttachmentDTO;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.upload.AttachmentType;
import com.devclimb.user.User;

// Tìm bài viết cộng đồng theo từ khóa và tag để Home hiển thị kết quả từ thanh tìm kiếm trên navbar.
@Service
public class PostSearchService {

	static final int DEFAULT_LIMIT = 20;
	static final int MAXIMUM_LIMIT = 50;
	static final int MAXIMUM_TEXT_LENGTH = 100;
	// Câu SQL có đúng chừng này ô nhóm tag; nhóm nào không dùng thì truyền danh sách chỉ có chuỗi rỗng.
	static final int MAXIMUM_TAG_GROUPS = 5;
	static final int MAXIMUM_TAGS_PER_GROUP = 5;
	private static final String ALTERNATIVE_SEPARATOR = "\\|\\|";
	// Giá trị thay thế cho ô nhóm không dùng: câu SQL luôn cần ít nhất một phần tử trong IN (...).
	private static final List<String> UNUSED_TAG_GROUP = List.of("");
	private static final String MATCH_EVERYTHING = "%";

	private final PostRepository postRepository;
	private final CommunityRepository communityRepository;
	private final AuthenticationService authenticationService;
	private final ReactionService reactionService;
	private final AttachmentRepository attachmentRepository;
	private final PostTagService postTagService;

	public PostSearchService(PostRepository postRepository, CommunityRepository communityRepository,
			AuthenticationService authenticationService, ReactionService reactionService,
			AttachmentRepository attachmentRepository, PostTagService postTagService) {
		this.postRepository = postRepository;
		this.communityRepository = communityRepository;
		this.authenticationService = authenticationService;
		this.reactionService = reactionService;
		this.attachmentRepository = attachmentRepository;
		this.postTagService = postTagService;
	}

	@Transactional(readOnly = true)
	public PostSearchResponse search(AuthenticatedFirebaseUser firebaseUser, String text, List<String> tags,
			Integer before, Integer limit) {
		User viewer = authenticationService.findCurrentUser(firebaseUser);
		String pattern = toPattern(text);
		List<List<String>> tagGroups = normalizeTagGroups(tags);
		int pageSize = clampLimit(limit);
		int beforeId = before == null ? Integer.MAX_VALUE : before;

		// Không có từ khóa lẫn tag thì không có gì để tìm, tránh quét toàn bộ bài viết.
		if (pattern.equals(MATCH_EVERYTHING) && tagGroups.isEmpty()) {
			return new PostSearchResponse(List.of(), null);
		}

		// Lấy dư một bài để biết còn trang sau hay không mà không cần đếm.
		List<Integer> ids = postRepository.searchCommunityPostIds(viewer.getId(), pattern, tagGroupSlot(tagGroups, 0),
				tagGroupSlot(tagGroups, 1), tagGroupSlot(tagGroups, 2), tagGroupSlot(tagGroups, 3),
				tagGroupSlot(tagGroups, 4), beforeId, pageSize + 1);
		boolean hasMore = ids.size() > pageSize;
		List<Integer> pageIds = hasMore ? ids.subList(0, pageSize) : ids;
		if (pageIds.isEmpty()) {
			return new PostSearchResponse(List.of(), null);
		}
		Integer nextCursor = hasMore ? pageIds.get(pageIds.size() - 1) : null;
		return new PostSearchResponse(hydrate(pageIds, viewer.getId()), nextCursor);
	}

	private List<HomePostItemDTO> hydrate(List<Integer> postIds, Integer viewerId) {
		Map<Integer, PostDTO> postById = postRepository.findFeedPostsByIds(postIds).stream()
				.collect(Collectors.toMap(PostDTO::id, Function.identity()));
		List<Integer> communityIds = postById.values().stream().map(PostDTO::communityId)
				.filter(id -> id != null).distinct().toList();
		Map<Integer, CommunityDTO> communityById = communityIds.isEmpty()
				? Map.of()
				: communityRepository.findViewableByIds(communityIds, viewerId).stream()
						.collect(Collectors.toMap(CommunityDTO::id, Function.identity()));
		Map<Integer, ReactionSummaryDTO> reactions = reactionService.summariesFor(postIds, viewerId);
		Map<Integer, List<Attachment>> attachmentsByPost = attachmentRepository.findByPostIdInOrderByIdAsc(postIds)
				.stream().collect(Collectors.groupingBy(Attachment::getPostId));
		Map<Integer, List<String>> tagsByPost = postTagService.tagsByPostIds(postIds);
		Map<Integer, Long> commentCounts = commentCountsFor(postIds);

		List<HomePostItemDTO> result = new ArrayList<>();
		for (Integer postId : postIds) {
			PostDTO base = postById.get(postId);
			CommunityDTO community = base == null ? null : communityById.get(base.communityId());
			if (community == null) {
				continue;
			}
			PostDTO enriched = withAttachments(base, attachmentsByPost.getOrDefault(postId, List.of()))
					.withReaction(reactions.get(postId))
					.withCommentCount(commentCounts.getOrDefault(postId, 0L));
			result.add(new HomePostItemDTO(enriched, community.name(), community.imageUrl(),
					tagsByPost.getOrDefault(postId, List.of())));
		}
		return result;
	}

	private Map<Integer, Long> commentCountsFor(List<Integer> postIds) {
		Map<Integer, Long> counts = new HashMap<>();
		for (Object[] row : postRepository.countCommentsByRootPostIds(postIds)) {
			counts.put(((Number) row[0]).intValue(), ((Number) row[1]).longValue());
		}
		return counts;
	}

	private static PostDTO withAttachments(PostDTO post, List<Attachment> attachments) {
		if (attachments.isEmpty()) {
			return post;
		}
		List<String> images = attachments.stream().filter(attachment -> attachment.getType() == AttachmentType.IMAGE)
				.map(Attachment::getUrl).toList();
		List<AttachmentDTO> files = attachments.stream()
				.filter(attachment -> attachment.getType() != AttachmentType.IMAGE).map(AttachmentDTO::of).toList();
		return post.withAttachments(images, files);
	}

	// Thoát % _ \ để người dùng gõ ký tự này thì tìm đúng ký tự đó, không thành ký tự đại diện của LIKE.
	static String toPattern(String text) {
		String trimmed = text == null ? "" : text.strip();
		if (trimmed.length() > MAXIMUM_TEXT_LENGTH) {
			trimmed = trimmed.substring(0, MAXIMUM_TEXT_LENGTH);
		}
		if (trimmed.isEmpty()) {
			return MATCH_EVERYTHING;
		}
		String escaped = trimmed.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
		return "%" + escaped + "%";
	}

	private static List<String> tagGroupSlot(List<List<String>> tagGroups, int index) {
		return index < tagGroups.size() ? tagGroups.get(index) : UNUSED_TAG_GROUP;
	}

	// Mỗi giá trị tag là một nhóm "a||b" (có a hoặc b); các nhóm nối với nhau bằng AND. Tag trong DB luôn viết thường,
	// không có dấu #; bỏ tag rỗng/trùng, nhóm rỗng thì bỏ, chỉ giữ MAXIMUM_TAG_GROUPS nhóm và MAXIMUM_TAGS_PER_GROUP tag đầu.
	static List<List<String>> normalizeTagGroups(List<String> tags) {
		if (tags == null) {
			return List.of();
		}
		List<List<String>> groups = new ArrayList<>();
		for (String value : tags) {
			if (groups.size() >= MAXIMUM_TAG_GROUPS) {
				break;
			}
			List<String> group = normalizeAlternatives(value);
			if (!group.isEmpty()) {
				groups.add(group);
			}
		}
		return List.copyOf(groups);
	}

	private static List<String> normalizeAlternatives(String value) {
		if (value == null) {
			return List.of();
		}
		Set<String> unique = new LinkedHashSet<>();
		for (String alternative : value.split(ALTERNATIVE_SEPARATOR)) {
			String name = alternative.strip().toLowerCase(Locale.ROOT);
			if (name.startsWith("#")) {
				name = name.substring(1).strip();
			}
			if (!name.isEmpty()) {
				unique.add(name);
			}
			if (unique.size() >= MAXIMUM_TAGS_PER_GROUP) {
				break;
			}
		}
		return List.copyOf(unique);
	}

	static int clampLimit(Integer limit) {
		if (limit == null || limit < 1) {
			return DEFAULT_LIMIT;
		}
		return Math.min(limit, MAXIMUM_LIMIT);
	}
}
