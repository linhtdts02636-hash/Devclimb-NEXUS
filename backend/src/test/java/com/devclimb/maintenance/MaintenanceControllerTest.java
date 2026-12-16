package com.devclimb.maintenance;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
import com.devclimb.support.ApiAuthenticationFilter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseToken;

@WebMvcTest(MaintenanceController.class)
class MaintenanceControllerTest {

	private static final String TOKEN = "valid-token";
	private static final String ENABLE_BODY = "{\"enabled\":true}";

	@Autowired
	private WebApplicationContext context;

	@MockitoBean
	private MaintenanceService maintenanceService;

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

	@Test
	void status_returnsCurrentState() throws Exception {
		when(maintenanceService.isEnabled()).thenReturn(true);

		mockMvc.perform(get("/api/maintenance").header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.enabled").value(true));
	}

	@Test
	void update_withAdminTokenSetsTheSwitch() throws Exception {
		when(maintenanceService.setEnabled(any(), eq(true))).thenReturn(new MaintenanceDTO(true));

		mockMvc.perform(put("/api/admin/maintenance")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
				.contentType(MediaType.APPLICATION_JSON)
				.content(ENABLE_BODY))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.enabled").value(true));
	}

	@Test
	void update_withoutTokenIsUnauthorized() throws Exception {
		mockMvc.perform(put("/api/admin/maintenance")
				.contentType(MediaType.APPLICATION_JSON)
				.content(ENABLE_BODY))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void update_byNonAdminIsForbidden() throws Exception {
		when(maintenanceService.setEnabled(any(), eq(true))).thenThrow(new ApiException(ErrorCode.ADMIN_REQUIRED));

		mockMvc.perform(put("/api/admin/maintenance")
				.header(HttpHeaders.AUTHORIZATION, "Bearer " + TOKEN)
				.contentType(MediaType.APPLICATION_JSON)
				.content(ENABLE_BODY))
				.andExpect(status().isForbidden());
	}
}
