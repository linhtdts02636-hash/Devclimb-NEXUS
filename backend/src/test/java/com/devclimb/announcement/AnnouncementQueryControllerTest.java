package com.devclimb.announcement;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.devclimb.post.AuthorDTO;

// Các endpoint đọc phải trả dữ liệu mà không cần Bearer token (khách vẫn xem được changelog/ribbon).
@WebMvcTest(AnnouncementQueryController.class)
class AnnouncementQueryControllerTest {

	private static final Integer ANNOUNCEMENT_ID = 9;

	@Autowired
	private WebApplicationContext context;

	@MockitoBean
	private AnnouncementService announcementService;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() {
		// Không gắn filter Firebase để mô phỏng đúng luồng GET công khai.
		mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
	}

	private AnnouncementDTO dto() {
		return new AnnouncementDTO(ANNOUNCEMENT_ID, "Launch night", "Details", AnnouncementType.RELEASE,
				new AuthorDTO(1, "Admin", null), Instant.parse("2026-12-12T10:00:00Z"), null, false, true);
	}

	@Test
	void list_returnsPageWithoutToken() throws Exception {
		AnnouncementSummaryDTO summary = new AnnouncementSummaryDTO(ANNOUNCEMENT_ID, "Launch night", "Details",
				AnnouncementType.RELEASE, new AuthorDTO(1, "Admin", null),
				Instant.parse("2026-12-12T10:00:00Z"), null, false, true);
		when(announcementService.list(0, 20))
				.thenReturn(new AnnouncementPageDTO(List.of(summary), 0, 20, 1, false, 0));

		mockMvc.perform(get("/api/announcements").param("page", "0").param("size", "20"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items[0].id").value(ANNOUNCEMENT_ID))
				.andExpect(jsonPath("$.items[0].type").value("RELEASE"))
				.andExpect(jsonPath("$.items[0].summary").value("Details"))
				.andExpect(jsonPath("$.items[0].published").value(true))
				.andExpect(jsonPath("$.pinnedCount").value(0));

		verify(announcementService).list(0, 20);
	}

	@Test
	void ribbon_isMappedBeforeDetailRouteWithoutToken() throws Exception {
		when(announcementService.ribbon())
				.thenReturn(List.of(new AnnouncementRibbonDTO(ANNOUNCEMENT_ID, "Launch night",
						AnnouncementType.RELEASE, Instant.parse("2026-12-12T10:00:00Z"))));

		mockMvc.perform(get("/api/announcements/ribbon"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].id").value(ANNOUNCEMENT_ID))
				.andExpect(jsonPath("$[0].type").value("RELEASE"));

		verify(announcementService).ribbon();
	}

	@Test
	void get_returnsFullAnnouncementWithoutToken() throws Exception {
		when(announcementService.get(ANNOUNCEMENT_ID)).thenReturn(dto());

		mockMvc.perform(get("/api/announcements/{id}", ANNOUNCEMENT_ID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.id").value(ANNOUNCEMENT_ID))
				.andExpect(jsonPath("$.content").value("Details"))
				.andExpect(jsonPath("$.pinned").value(false))
				.andExpect(jsonPath("$.published").value(true));

		verify(announcementService).get(ANNOUNCEMENT_ID);
	}
}
