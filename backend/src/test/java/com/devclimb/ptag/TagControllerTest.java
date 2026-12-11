package com.devclimb.ptag;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

// Kiểm thử HTTP cho TagController (LI-I-03).
@ExtendWith(MockitoExtension.class)
@Tag("controller")
class TagControllerTest {

	@Mock
	private PtagRepository ptagRepository;

	@Test
	void findTags_returnsTagUsageList() throws Exception {
		// Kiểm tra ánh xạ cặp (tên tag, số puzzle sử dụng) sang JSON TagDTO.
		when(ptagRepository.findTagUsage()).thenReturn(List.<Object[]>of(
				new Object[] { "dp", 5L },
				new Object[] { "graphs", 2L }));

		MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new TagController(ptagRepository)).build();

		mockMvc.perform(get("/api/tags"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].name").value("dp"))
				.andExpect(jsonPath("$[0].puzzleCount").value(5))
				.andExpect(jsonPath("$[1].name").value("graphs"));
	}
}
