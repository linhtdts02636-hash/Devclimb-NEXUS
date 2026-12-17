package com.devclimb.posttag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.post.Post;

// Test thẻ #tag bài viết: trích xuất từ HTML/text, tạo thẻ mới,
// đồng bộ liên kết post-tag khi sửa bài và gom thẻ theo lô post.
@ExtendWith(MockitoExtension.class)
class PostTagServiceTest {

	@Mock
	private PostTagRepository postTagRepository;

	@Mock
	private PostTagLinkRepository postTagLinkRepository;

	@InjectMocks
	private PostTagService postTagService;

	// Kiểm thử trích xuất #tag từ nội dung HTML và bỏ trùng lặp.
	@Test
	void extractTagNamesStripsHtmlAndDeduplicates() {
		List<String> tags = postTagService.extractTagNames(
				"<p>Solving #DP and #Graph-Theory, also #dp!</p>");

		assertThat(tags).containsExactly("dp", "graph-theory");
	}

	// Kiểm thử đồng bộ thẻ mới: xóa liên kết cũ, upsert thẻ mới và lưu liên kết mới.
	@Test
	void syncPostTagsCreatesMissingTagsAndLinksPost() {
		Post post = mock(Post.class);
		when(post.getId()).thenReturn(15);
		PostTag dpTag = new PostTag("dp");
		PostTag newTag = new PostTag("newtag");
		when(postTagRepository.findByNameIn(List.of("dp", "newtag"))).thenReturn(List.of(newTag, dpTag));

		List<String> saved = postTagService.syncPostTags(post, "<p>Using #dp and #NewTag</p>");

		verify(postTagLinkRepository).deleteByPostId(15);
		verify(postTagRepository).insertIfAbsent("dp");
		verify(postTagRepository).insertIfAbsent("newtag");
		verify(postTagLinkRepository).saveAll(anyList());
		assertThat(saved).containsExactly("dp", "newtag");
	}

	// Kiểm thử nạp danh sách thẻ theo lô bài viết.
	@Test
	void tagsByPostIdsGroupsTagNames() {
		when(postTagLinkRepository.findTagNamesByPostIds(List.of(10, 11))).thenReturn(List.of(
				new Object[] { 10, "dp" },
				new Object[] { 10, "math" }));

		Map<Integer, List<String>> grouped = postTagService.tagsByPostIds(List.of(10, 11));

		assertThat(grouped.get(10)).containsExactly("dp", "math");
		assertThat(grouped).doesNotContainKey(11);
	}
}
