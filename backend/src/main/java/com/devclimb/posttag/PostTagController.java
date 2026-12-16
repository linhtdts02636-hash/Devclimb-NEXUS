package com.devclimb.posttag;

import java.util.List;
import java.util.Locale;

import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/post-tags")
public class PostTagController {

	private final PostTagRepository postTagRepository;

	public PostTagController(PostTagRepository postTagRepository) {
		this.postTagRepository = postTagRepository;
	}

	// Trả về tối đa 10 thẻ bài viết khớp từ khóa kèm số lượt dùng, dùng cho gợi ý #tag.
	@GetMapping
	@Transactional(readOnly = true)
	public List<PostTagDTO> listTags(@RequestParam(required = false) String search) {
		String pattern = "%" + normalizeSearch(search) + "%";
		return postTagRepository.findTagUsage(pattern).stream()
				.map(row -> new PostTagDTO(
						((Number) row[0]).intValue(),
						(String) row[1],
						((Number) row[2]).longValue()))
				.toList();
	}

	private String normalizeSearch(String raw) {
		if (raw == null) {
			return "";
		}
		return raw.trim()
				.toLowerCase(Locale.ROOT)
				.replace("\\", "\\\\")
				.replace("%", "\\%")
				.replace("_", "\\_");
	}
}
