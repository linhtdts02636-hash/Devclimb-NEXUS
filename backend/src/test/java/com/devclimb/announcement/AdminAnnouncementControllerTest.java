package com.devclimb.announcement;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.post.AuthorDTO;
import com.devclimb.support.ApiAuthenticationFilter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;

// Endpoint ghi vẫn phải qua filter Firebase, sau đó service kiểm tra quyền platform admin.
@WebMvcTest(AdminAnnouncementController.class)
class AdminAnnouncementControllerTest {

	private static final String TOKEN = "valid-token";
	private static final Integer ANNOUNCEMENT_ID = 9;

	@Autowired
	private WebApplicationContext context;

	@MockitoBean
	private AnnouncementService announcementService;

	@MockitoBean
	private FirebaseAuth firebaseAuth;

	private MockMvc mockMvc;

	@BeforeEach
	void setUp() throws Exception {
		FirebaseToken token = mock(FirebaseToken.class);
		when(token.getUid()).thenReturn("firebase-admin");
		when(token.getEmail()).thenReturn("admin@devclimb.dev");
		when(token.getName()).thenReturn("Admin");
		when(token.getPicture()).thenReturn(null);
		when(token.isEmailVerified()).thenReturn(true);
		when(token.getClaims()).thenReturn(Map.of());
		when(firebaseAuth.verifyIdToken(TOKEN, true)).thenReturn(token);

		mockMvc = MockMvcBuilders.webAppContextSetup(context)
				.addFilters(new ApiAuthenticationFilter(firebaseAuth))
				.build();
	}

	private static String bearer() {
		return "Bearer " + TOKEN;
	}

	private AnnouncementDTO dto(boolean pinned) {
		return dto(pinned, true);
	}

	private AnnouncementDTO dto(boolean pinned, boolean published) {
		return new AnnouncementDTO(ANNOUNCEMENT_ID, "Launch night", "Details", AnnouncementType.RELEASE,
				new AuthorDTO(1, "Admin", null), Instant.parse("2026-12-12T10:00:00Z"), null, pinned, published);
	}

	@Test
	void manage_withAdminTokenReturnsDraftsToo() throws Exception {
		AnnouncementSummaryDTO draft = new AnnouncementSummaryDTO(ANNOUNCEMENT_ID, "Draft", "Hidden",
				AnnouncementType.GENERAL, new AuthorDTO(1, "Admin", null),
				Instant.parse("2026-12-12T10:00:00Z"), null, false, false);
		when(announcementService.listForAdmin(any(), eq(0), eq(20)))
				.thenReturn(new AnnouncementPageDTO(List.of(draft), 0, 20, 1, false, 0));

		mockMvc.perform(get("/api/announcements/manage")
				.param("page", "0")
				.param("size", "20")
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.items[0].published").value(false))
				.andExpect(jsonPath("$.items[0].title").value("Draft"));
	}

	@Test
	void manageDetail_withAdminTokenReturnsDraft() throws Exception {
		when(announcementService.getForAdmin(any(), eq(ANNOUNCEMENT_ID))).thenReturn(dto(false, false));

		mockMvc.perform(get("/api/announcements/manage/{id}", ANNOUNCEMENT_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.published").value(false));
	}

	@Test
	void manage_withoutTokenReturnsUnauthorized() throws Exception {
		mockMvc.perform(get("/api/announcements/manage"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("MISSING_TOKEN"));

		verifyNoInteractions(announcementService);
	}

	@Test
	void create_withAdminTokenReturnsCreated() throws Exception {
		when(announcementService.create(any(), any())).thenReturn(dto(false));

		mockMvc.perform(post("/api/announcements")
				.header(HttpHeaders.AUTHORIZATION, bearer())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"title":"Launch night","content":"Details","type":"RELEASE"}
						"""))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(ANNOUNCEMENT_ID))
				.andExpect(jsonPath("$.type").value("RELEASE"))
				.andExpect(jsonPath("$.pinned").value(false));
	}

	@Test
	void create_withoutTokenReturnsUnauthorizedAndNeverCallsService() throws Exception {
		mockMvc.perform(post("/api/announcements")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"title":"Launch night","content":"Details","type":"RELEASE"}
						"""))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("MISSING_TOKEN"));

		verifyNoInteractions(announcementService);
	}

	@Test
	void create_nonAdminReturnsForbidden() throws Exception {
		when(announcementService.create(any(), any()))
				.thenThrow(new ApiException(ErrorCode.PLATFORM_ADMIN_REQUIRED));

		mockMvc.perform(post("/api/announcements")
				.header(HttpHeaders.AUTHORIZATION, bearer())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"title":"Launch night","content":"Details","type":"RELEASE"}
						"""))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("PLATFORM_ADMIN_REQUIRED"));
	}

	@Test
	void update_withAdminTokenReturnsUpdatedAnnouncement() throws Exception {
		when(announcementService.update(any(), eq(ANNOUNCEMENT_ID), any())).thenReturn(dto(false));

		mockMvc.perform(put("/api/announcements/{id}", ANNOUNCEMENT_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer())
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"title":"Launch night","content":"Details","type":"RELEASE"}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.title").value("Launch night"));

		verify(announcementService).update(any(), eq(ANNOUNCEMENT_ID), any());
	}

	@Test
	void update_withoutTokenReturnsUnauthorized() throws Exception {
		mockMvc.perform(put("/api/announcements/{id}", ANNOUNCEMENT_ID)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"title":"Launch night","content":"Details","type":"RELEASE"}
						"""))
				.andExpect(status().isUnauthorized());

		verifyNoInteractions(announcementService);
	}

	@Test
	void pin_returnsPinnedAnnouncement() throws Exception {
		when(announcementService.pin(any(), eq(ANNOUNCEMENT_ID))).thenReturn(dto(true));

		mockMvc.perform(patch("/api/announcements/{id}/pin", ANNOUNCEMENT_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.pinned").value(true));
	}

	@Test
	void pin_atLimitReturnsConflict() throws Exception {
		when(announcementService.pin(any(), eq(ANNOUNCEMENT_ID)))
				.thenThrow(new ApiException(ErrorCode.ANNOUNCEMENT_PIN_LIMIT_REACHED));

		mockMvc.perform(patch("/api/announcements/{id}/pin", ANNOUNCEMENT_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("ANNOUNCEMENT_PIN_LIMIT_REACHED"));
	}

	@Test
	void unpin_returnsUnpinnedAnnouncement() throws Exception {
		when(announcementService.unpin(any(), eq(ANNOUNCEMENT_ID))).thenReturn(dto(false));

		mockMvc.perform(patch("/api/announcements/{id}/unpin", ANNOUNCEMENT_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.pinned").value(false));
	}

	@Test
	void delete_withAdminTokenReturnsOlderNeighbourId() throws Exception {
		when(announcementService.delete(any(), eq(ANNOUNCEMENT_ID)))
				.thenReturn(new AnnouncementDeleteResult(5));

		mockMvc.perform(delete("/api/announcements/{id}", ANNOUNCEMENT_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nextAnnouncementId").value(5));

		verify(announcementService).delete(any(), eq(ANNOUNCEMENT_ID));
	}

	@Test
	void delete_withoutTokenReturnsUnauthorized() throws Exception {
		mockMvc.perform(delete("/api/announcements/{id}", ANNOUNCEMENT_ID))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("MISSING_TOKEN"));

		verifyNoInteractions(announcementService);
	}

	@Test
	void delete_nonAdminReturnsForbidden() throws Exception {
		when(announcementService.delete(any(), eq(ANNOUNCEMENT_ID)))
				.thenThrow(new ApiException(ErrorCode.PLATFORM_ADMIN_REQUIRED));

		mockMvc.perform(delete("/api/announcements/{id}", ANNOUNCEMENT_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.code").value("PLATFORM_ADMIN_REQUIRED"));
	}

	@Test
	void delete_missingAnnouncementReturnsNotFound() throws Exception {
		when(announcementService.delete(any(), eq(ANNOUNCEMENT_ID)))
				.thenThrow(new ApiException(ErrorCode.ANNOUNCEMENT_NOT_FOUND));

		mockMvc.perform(delete("/api/announcements/{id}", ANNOUNCEMENT_ID)
				.header(HttpHeaders.AUTHORIZATION, bearer()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("ANNOUNCEMENT_NOT_FOUND"));
	}

	@Test
	void writeEndpointsWithoutTokenAreRejected() throws Exception {
		mockMvc.perform(patch("/api/announcements/{id}/pin", ANNOUNCEMENT_ID))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(patch("/api/announcements/{id}/unpin", ANNOUNCEMENT_ID))
				.andExpect(status().isUnauthorized());

		verifyNoInteractions(announcementService);
	}
}
