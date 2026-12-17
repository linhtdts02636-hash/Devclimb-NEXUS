package com.devclimb.posttag;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.devclimb.common.exception.GlobalExceptionHandler;

// Test lớp HTTP #tag bài viết: chuẩn hóa tìm kiếm, ánh xạ postCount
// và trả danh sách tối đa 10 kết quả kèm id/name/usage.
@ExtendWith(MockitoExtension.class)
@Tag("controller")
class PostTagControllerTest {

	@Mock
	private PostTagRepository postTagRepository;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		mockMvc = MockMvcBuilders.standaloneSetup(new PostTagController(postTagRepository))
				.setControllerAdvice(new GlobalExceptionHandler())
				.build();
	}

	// Kiểm thử tìm kiếm thẻ bài viết trả về id, name và postCount theo pattern chuẩn hóa.
	@Test
	void listTagsReturnsMatchingTagsWithPostCounts() throws Exception {
		when(postTagRepository.findTagUsage("%dp%")).thenReturn(List.of(
				new Object[] { 1, "dp", 12L },
				new Object[] { 2, "dp-bitmask", 3L }));

		mockMvc.perform(get("/api/post-tags").param("search", " DP "))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(1))
				.andExpect(jsonPath("$[0].name").value("dp"))
				.andExpect(jsonPath("$[0].postCount").value(12))
				.andExpect(jsonPath("$[1].name").value("dp-bitmask"))
				.andExpect(jsonPath("$[1].postCount").value(3));

		verify(postTagRepository).findTagUsage("%dp%");
	}
}
