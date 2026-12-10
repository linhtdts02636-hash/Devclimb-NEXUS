package com.devclimb.community;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.puzzle.PuzzleService;

@Tag("unit")
class CommunityControllerExploreTest {

	private final CommunityExploreService communityExploreService = mock(CommunityExploreService.class);
	private final CommunityController communityController = new CommunityController(mock(CommunityService.class),
			communityExploreService, mock(PuzzleService.class));
	private final AuthenticatedFirebaseUser firebaseUser = new AuthenticatedFirebaseUser("uid", "a@b.c", "A", null, true,
			"password");

	@Test
	void keepsACommaInsideOneTag() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addParameter("ctag", "a,b");

		communityController.explore(firebaseUser, null, request, "members", 0, 12);

		verify(communityExploreService).explore(firebaseUser, null, List.of("a,b"), "members", 0, 12);
	}

	@Test
	void readsRepeatedCtagParametersInOrder() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addParameter("ctag", "java", "graphs");

		communityController.explore(firebaseUser, "code", request, "newest", 1, 12);

		verify(communityExploreService).explore(firebaseUser, "code", List.of("java", "graphs"), "newest", 1, 12);
	}

	@Test
	void passesAnEmptyListWhenThereIsNoCtag() {
		communityController.explore(firebaseUser, null, new MockHttpServletRequest(), "members", 0, 12);

		verify(communityExploreService).explore(firebaseUser, null, List.of(), "members", 0, 12);
	}
}
