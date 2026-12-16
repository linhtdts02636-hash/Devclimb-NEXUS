package com.devclimb.posttag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.devclimb.post.Post;

@Service
public class PostTagService {

	private static final int MAXIMUM_TAGS_PER_POST = 10;
	private static final Pattern HASHTAG_PATTERN = Pattern
			.compile("(?:^|\\s)#([a-zA-Z0-9_-]{1,50})(?=$|[\\s.,!?;:)\\]}\"'<])");
	private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]*>");

	private final PostTagRepository postTagRepository;
	private final PostTagLinkRepository postTagLinkRepository;

	public PostTagService(PostTagRepository postTagRepository, PostTagLinkRepository postTagLinkRepository) {
		this.postTagRepository = postTagRepository;
		this.postTagLinkRepository = postTagLinkRepository;
	}

	// Trích xuất danh sách tên #tag hợp lệ từ nội dung HTML/text (chuẩn hóa chữ thường, không trùng).
	public List<String> extractTagNames(String content) {
		if (content == null || content.isBlank()) {
			return List.of();
		}
		String plain = HTML_TAG_PATTERN.matcher(content).replaceAll(" ").replace("&nbsp;", " ");
		Matcher matcher = HASHTAG_PATTERN.matcher(plain);
		Set<String> unique = new LinkedHashSet<>();
		while (matcher.find()) {
			unique.add(matcher.group(1).toLowerCase(Locale.ROOT));
			if (unique.size() >= MAXIMUM_TAGS_PER_POST) {
				break;
			}
		}
		return List.copyOf(unique);
	}

	// Đồng bộ thẻ của bài viết: tự tạo thẻ mới nếu chưa tồn tại và gắn liên kết post_tag.
	@Transactional
	public List<String> syncPostTags(Post post, String content) {
		if (post == null || post.getId() == null) {
			return List.of();
		}
		postTagLinkRepository.deleteByPostId(post.getId());
		List<String> tagNames = extractTagNames(content);
		if (tagNames.isEmpty()) {
			return List.of();
		}
		for (String name : tagNames) {
			postTagRepository.insertIfAbsent(name);
		}
		List<PostTag> resolved = postTagRepository.findByNameIn(tagNames);
		List<PostTagLink> links = resolved.stream()
				.map(tag -> new PostTagLink(tag, post))
				.toList();
		postTagLinkRepository.saveAll(links);
		return resolved.stream().map(PostTag::getName).sorted().toList();
	}

	// Nạp danh sách tên thẻ theo lô cho nhiều bài viết.
	@Transactional(readOnly = true)
	public Map<Integer, List<String>> tagsByPostIds(List<Integer> postIds) {
		if (postIds == null || postIds.isEmpty()) {
			return Map.of();
		}
		Map<Integer, List<String>> result = new LinkedHashMap<>();
		for (Object[] row : postTagLinkRepository.findTagNamesByPostIds(postIds)) {
			Integer postId = ((Number) row[0]).intValue();
			String tagName = (String) row[1];
			result.computeIfAbsent(postId, ignored -> new ArrayList<>()).add(tagName);
		}
		return result;
	}
}
