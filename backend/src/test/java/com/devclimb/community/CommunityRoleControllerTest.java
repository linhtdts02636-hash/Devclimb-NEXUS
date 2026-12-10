package com.devclimb.community;

import static com.devclimb.support.WebMvcSupport.BEARER_EXPIRED;
import static com.devclimb.support.WebMvcSupport.BEARER_VALID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;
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

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;

import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.puzzle.PuzzleService;
import com.devclimb.role.RoleController;
import com.devclimb.role.RoleDTO;
import com.devclimb.role.RoleService;
import com.devclimb.role.RoleType;
import com.devclimb.role.SaveRoleRequest;
import com.devclimb.support.WebMvcSupport;
import com.google.firebase.auth.FirebaseAuth;

// KH-I-03, phần cộng đồng và vai trò (warn / ban / maxWarns thuộc ModerationController nên để lại sau).
@WebMvcTest(controllers = { CommunityController.class, RoleController.class })
@Import(WebMvcSupport.FirebaseFilterConfiguration.class)
@Tag("controller")
class CommunityRoleControllerTest {

	private static final String CREATE_BODY = "{\"name\":\"algorithms\",\"shoutout\":\"Hello\",\"isPublic\":true,"
			+ "\"imageUrl\":null,\"bannerUrl\":null,\"tags\":[\"java\"]}";
	private static final String ROLE_BODY = "{\"name\":\"Mods\",\"color\":\"#4AD08A\",\"permissions\":[\"MENTION_EVERYONE\"]}";

	@Autowired
	private WebApplicationContext webApplicationContext;
	@Autowired
	private FirebaseAuth firebaseAuth;
	@MockitoBean
	private CommunityService communityService;
	@MockitoBean
	private CommunityExploreService communityExploreService;
	@MockitoBean
	private PuzzleService puzzleService;
	@MockitoBean
	private RoleService roleService;
	private MockMvc mockMvc;

	@BeforeEach
	void givenSignedInUser() {
		WebMvcSupport.acceptValidTokenAndRejectExpiredOne(firebaseAuth);
		mockMvc = WebMvcSupport.mockMvcWithFirebaseFilter(webApplicationContext, firebaseAuth);
		reset(communityService, communityExploreService, puzzleService, roleService);
	}

	private static CommunityDTO communityDto(int id, String name, boolean owner) {
		return CommunityDTO.of(community(id, name), 3, true, owner);
	}

	private static Community community(int id, String name) {
		return com.devclimb.support.TestData.community(id, name, true, 3);
	}

	private static RoleDTO roleDto(int id, String name) {
		return new RoleDTO(id, name, "#4AD08A", RoleType.CUSTOM, List.of("MENTION_EVERYONE"), 2);
	}

	// ---- CommunityController ----

	@Test
	void creatingACommunityReturns201WithTheNewCommunity() throws Exception {
		when(communityService.create(any(), any())).thenReturn(communityDto(10, "algorithms", true));

		mockMvc.perform(post("/api/communities").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.id").value(10))
				.andExpect(jsonPath("$.name").value("algorithms"))
				.andExpect(jsonPath("$.membership.isOwner").value(true));

		ArgumentCaptor<CreateCommunityRequest> request = ArgumentCaptor.forClass(CreateCommunityRequest.class);
		verify(communityService).create(any(), request.capture());
		assertThat(request.getValue().name()).isEqualTo("algorithms");
		assertThat(request.getValue().isPublic()).isTrue();
		assertThat(request.getValue().tags()).containsExactly("java");
	}

	@Test
	void invalidCommunityNameIsABadRequest() throws Exception {
		when(communityService.create(any(), any())).thenThrow(new ApiException(ErrorCode.COMMUNITY_NAME_INVALID));

		mockMvc.perform(post("/api/communities").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY.replace("algorithms", "Bad Name!")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("COMMUNITY_NAME_INVALID"));
	}

	@Test
	void takenCommunityNameIsAConflict() throws Exception {
		when(communityService.create(any(), any())).thenThrow(new ApiException(ErrorCode.COMMUNITY_NAME_TAKEN));

		mockMvc.perform(post("/api/communities").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
				.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("COMMUNITY_NAME_TAKEN"));
	}

	@Test
	void malformedCreateBodyIsABadRequest() throws Exception {
		mockMvc.perform(post("/api/communities").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{broken")).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

		verifyNoInteractions(communityService);
	}

	@Test
	void readingACommunityReturnsItsDetails() throws Exception {
		when(communityService.get(any(), eq("algorithms"))).thenReturn(communityDto(10, "algorithms", false));

		mockMvc.perform(get("/api/communities/algorithms").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").value("algorithms"))
				.andExpect(jsonPath("$.memberCount").value(3))
				.andExpect(jsonPath("$.maxWarns").value(3));
	}

	@Test
	void unknownOrHiddenCommunityIsNotFound() throws Exception {
		when(communityService.get(any(), eq("ghost"))).thenThrow(new ApiException(ErrorCode.COMMUNITY_NOT_FOUND));

		mockMvc.perform(get("/api/communities/ghost").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("COMMUNITY_NOT_FOUND"));
	}

	@Test
	void updatingACommunityAsOwnerReturnsTheUpdatedCommunity() throws Exception {
		when(communityService.update(any(), eq("algorithms"), any())).thenReturn(communityDto(10, "algorithms", true));

		mockMvc.perform(patch("/api/communities/algorithms").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY.replace("Hello", "New description")))
				.andExpect(status().isOk());

		ArgumentCaptor<UpdateCommunityRequest> request = ArgumentCaptor.forClass(UpdateCommunityRequest.class);
		verify(communityService).update(any(), eq("algorithms"), request.capture());
		assertThat(request.getValue().shoutout()).isEqualTo("New description");
	}

	@Test
	void updatingACommunityYouDoNotOwnIsForbidden() throws Exception {
		when(communityService.update(any(), eq("algorithms"), any()))
				.thenThrow(new ApiException(ErrorCode.COMMUNITY_FORBIDDEN));

		mockMvc.perform(patch("/api/communities/algorithms").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("COMMUNITY_FORBIDDEN"));
	}

	@Test
	void deletingACommunityReturnsNoContent() throws Exception {
		mockMvc.perform(delete("/api/communities/algorithms").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"confirmName\":\"algorithms\"}"))
				.andExpect(status().isNoContent());

		ArgumentCaptor<DeleteCommunityRequest> request = ArgumentCaptor.forClass(DeleteCommunityRequest.class);
		verify(communityService).delete(any(), eq("algorithms"), request.capture());
		assertThat(request.getValue().confirmName()).isEqualTo("algorithms");
	}

	@Test
	void deletingWithTheWrongConfirmationNameIsABadRequest() throws Exception {
		doThrow(new ApiException(ErrorCode.DELETE_CONFIRMATION_MISMATCH)).when(communityService).delete(any(),
				eq("algorithms"), any());

		mockMvc.perform(delete("/api/communities/algorithms").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content("{\"confirmName\":\"nope\"}"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("DELETE_CONFIRMATION_MISMATCH"));
	}

	@Test
	void joiningACommunityReturnsTheCommunityWithMembership() throws Exception {
		when(communityService.join(any(), eq("algorithms"))).thenReturn(communityDto(10, "algorithms", false));

		mockMvc.perform(post("/api/communities/algorithms/members").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk()).andExpect(jsonPath("$.membership.isMember").value(true));
	}

	@Test
	void joiningTwiceIsAConflict() throws Exception {
		when(communityService.join(any(), eq("algorithms"))).thenThrow(new ApiException(ErrorCode.ALREADY_MEMBER));

		mockMvc.perform(post("/api/communities/algorithms/members").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ALREADY_MEMBER"));
	}

	@Test
	void bannedUserCannotJoin() throws Exception {
		when(communityService.join(any(), eq("algorithms"))).thenThrow(new ApiException(ErrorCode.USER_BANNED));

		mockMvc.perform(post("/api/communities/algorithms/members").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("USER_BANNED"));
	}

	@Test
	void leavingACommunityReturnsNoContent() throws Exception {
		mockMvc.perform(delete("/api/communities/algorithms/members/me").header(HttpHeaders.AUTHORIZATION,
				BEARER_VALID)).andExpect(status().isNoContent());

		verify(communityService).leave(any(), eq("algorithms"));
	}

	@Test
	void ownerCannotLeave() throws Exception {
		doThrow(new ApiException(ErrorCode.OWNER_CANNOT_LEAVE)).when(communityService).leave(any(), eq("algorithms"));

		mockMvc.perform(delete("/api/communities/algorithms/members/me").header(HttpHeaders.AUTHORIZATION,
				BEARER_VALID)).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("OWNER_CANNOT_LEAVE"));
	}

	@Test
	void listByIdsParsesTheIdList() throws Exception {
		when(communityService.listByIds(any(), eq(List.of(1, 2)))).thenReturn(List.of(communityDto(1, "one", false)));

		mockMvc.perform(get("/api/communities").param("ids", "1,2").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
	}

	@Test
	void tooManyIdsIsABadRequest() throws Exception {
		when(communityService.listByIds(any(), any())).thenThrow(new ApiException(ErrorCode.TOO_MANY_IDS));

		mockMvc.perform(get("/api/communities").param("ids", "1,2,3").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("TOO_MANY_IDS"));
	}

	@Test
	void nonNumericIdsAreABadRequest() throws Exception {
		mockMvc.perform(get("/api/communities").param("ids", "a,b").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isBadRequest());

		verifyNoInteractions(communityService);
	}

	@Test
	void joinedCommunitiesAreListed() throws Exception {
		when(communityService.listJoined(any())).thenReturn(List.of(communityDto(1, "one", true)));

		mockMvc.perform(get("/api/communities/mine").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0].name").value("one"));
	}

	// ---- RoleController ----

	@Test
	void rolesOfACommunityAreListed() throws Exception {
		when(roleService.listRoles(any(), eq("algorithms"))).thenReturn(List.of(roleDto(1, "Mods")));

		mockMvc.perform(get("/api/communities/algorithms/roles").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[0].name").value("Mods"))
				.andExpect(jsonPath("$[0].type").value("CUSTOM"))
				.andExpect(jsonPath("$[0].memberCount").value(2));
	}

	@Test
	void creatingARoleReturns201() throws Exception {
		when(roleService.createRole(any(), eq("algorithms"), any())).thenReturn(roleDto(7, "Mods"));

		mockMvc.perform(post("/api/communities/algorithms/roles").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(ROLE_BODY))
				.andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(7));

		ArgumentCaptor<SaveRoleRequest> request = ArgumentCaptor.forClass(SaveRoleRequest.class);
		verify(roleService).createRole(any(), eq("algorithms"), request.capture());
		assertThat(request.getValue().permissions()).containsExactly("MENTION_EVERYONE");
	}

	@Test
	void creatingARoleWithoutPermissionIsForbidden() throws Exception {
		when(roleService.createRole(any(), eq("algorithms"), any()))
				.thenThrow(new ApiException(ErrorCode.PERMISSION_DENIED));

		mockMvc.perform(post("/api/communities/algorithms/roles").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(ROLE_BODY))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("PERMISSION_DENIED"));
	}

	@Test
	void duplicateRoleNameIsAConflict() throws Exception {
		when(roleService.createRole(any(), eq("algorithms"), any())).thenThrow(new ApiException(ErrorCode.ROLE_NAME_TAKEN));

		mockMvc.perform(post("/api/communities/algorithms/roles").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(ROLE_BODY)).andExpect(status().isConflict());
	}

	@Test
	void invalidRoleColorIsABadRequest() throws Exception {
		when(roleService.createRole(any(), eq("algorithms"), any()))
				.thenThrow(new ApiException(ErrorCode.ROLE_COLOR_INVALID));

		mockMvc.perform(post("/api/communities/algorithms/roles").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(ROLE_BODY.replace("#4AD08A", "green")))
				.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ROLE_COLOR_INVALID"));
	}

	@Test
	void updatingARoleReturnsTheUpdatedRole() throws Exception {
		when(roleService.updateRole(any(), eq("algorithms"), eq(7), any())).thenReturn(roleDto(7, "Moderators"));

		mockMvc.perform(patch("/api/communities/algorithms/roles/7").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(ROLE_BODY.replace("Mods", "Moderators")))
				.andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Moderators"));
	}

	@Test
	void updatingAMissingRoleIsNotFound() throws Exception {
		when(roleService.updateRole(any(), eq("algorithms"), eq(99), any()))
				.thenThrow(new ApiException(ErrorCode.ROLE_NOT_FOUND));

		mockMvc.perform(patch("/api/communities/algorithms/roles/99").header(HttpHeaders.AUTHORIZATION, BEARER_VALID)
				.contentType(MediaType.APPLICATION_JSON).content(ROLE_BODY))
				.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ROLE_NOT_FOUND"));
	}

	@Test
	void deletingARoleReturnsNoContent() throws Exception {
		mockMvc.perform(delete("/api/communities/algorithms/roles/7").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isNoContent());

		verify(roleService).deleteRole(any(), eq("algorithms"), eq(7));
	}

	@Test
	void protectedOwnerAndMemberRolesCannotBeDeleted() throws Exception {
		doThrow(new ApiException(ErrorCode.ROLE_PROTECTED)).when(roleService).deleteRole(any(), eq("algorithms"), eq(1));

		mockMvc.perform(delete("/api/communities/algorithms/roles/1").header(HttpHeaders.AUTHORIZATION, BEARER_VALID))
				.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ROLE_PROTECTED"));
	}

	@Test
	void assigningARoleToAMemberReturnsNoContent() throws Exception {
		mockMvc.perform(put("/api/communities/algorithms/members/5/roles/7").header(HttpHeaders.AUTHORIZATION,
				BEARER_VALID)).andExpect(status().isNoContent());

		verify(roleService).assignRole(any(), eq("algorithms"), eq(5), eq(7));
	}

	@Test
	void assigningARoleToANonMemberIsNotFound() throws Exception {
		doThrow(new ApiException(ErrorCode.MEMBER_NOT_FOUND)).when(roleService).assignRole(any(), eq("algorithms"),
				eq(99), eq(7));

		mockMvc.perform(put("/api/communities/algorithms/members/99/roles/7").header(HttpHeaders.AUTHORIZATION,
				BEARER_VALID)).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("MEMBER_NOT_FOUND"));
	}

	@Test
	void assigningARoleWithoutPermissionIsForbidden() throws Exception {
		doThrow(new ApiException(ErrorCode.PERMISSION_DENIED)).when(roleService).assignRole(any(), eq("algorithms"),
				eq(5), eq(7));

		mockMvc.perform(put("/api/communities/algorithms/members/5/roles/7").header(HttpHeaders.AUTHORIZATION,
				BEARER_VALID)).andExpect(status().isForbidden());
	}

	@Test
	void removingARoleFromAMemberReturnsNoContent() throws Exception {
		mockMvc.perform(delete("/api/communities/algorithms/members/5/roles/7").header(HttpHeaders.AUTHORIZATION,
				BEARER_VALID)).andExpect(status().isNoContent());

		verify(roleService).unassignRole(any(), eq("algorithms"), eq(5), eq(7));
	}

	@Test
	void removingAMemberReturnsNoContentAndProtectsTheOwner() throws Exception {
		mockMvc.perform(delete("/api/communities/algorithms/members/5").header(HttpHeaders.AUTHORIZATION,
				BEARER_VALID)).andExpect(status().isNoContent());
		doThrow(new ApiException(ErrorCode.MEMBER_PROTECTED)).when(roleService).removeMember(any(), eq("algorithms"),
				eq(1));

		mockMvc.perform(delete("/api/communities/algorithms/members/1").header(HttpHeaders.AUTHORIZATION,
				BEARER_VALID)).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("MEMBER_PROTECTED"));
	}

	// ---- chung ----

	@Test
	void everyCommunityAndRoleEndpointRejectsAnonymousCalls() throws Exception {
		mockMvc.perform(post("/api/communities").contentType(MediaType.APPLICATION_JSON).content(CREATE_BODY))
				.andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/communities/algorithms")).andExpect(status().isUnauthorized());
		mockMvc.perform(post("/api/communities/algorithms/members")).andExpect(status().isUnauthorized());
		mockMvc.perform(get("/api/communities/algorithms/roles")).andExpect(status().isUnauthorized());
		mockMvc.perform(put("/api/communities/algorithms/members/5/roles/7")).andExpect(status().isUnauthorized());

		verifyNoInteractions(communityService, roleService);
	}

	@Test
	void expiredTokenIsUnauthorized() throws Exception {
		mockMvc.perform(get("/api/communities/algorithms").header(HttpHeaders.AUTHORIZATION, BEARER_EXPIRED))
				.andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("INVALID_TOKEN"));

		verifyNoInteractions(communityService);
	}

}
