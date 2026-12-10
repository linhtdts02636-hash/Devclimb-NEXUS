package com.devclimb.community;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.puzzle.PuzzleService;

// Lớp này kiểm thử các kịch bản của cộng đồng controller khám phá bằng JUnit 5 và Mockito.
class CommunityControllerExploreTest {

	private final CommunityExploreService communityExploreService = mock(CommunityExploreService.class);
	private final CommunityController communityController = new CommunityController(mock(CommunityService.class),
			communityExploreService, mock(PuzzleService.class));
	private final AuthenticatedFirebaseUser firebaseUser = new AuthenticatedFirebaseUser("uid", "a@b.c", "A", null, true,
			"password");

	// Tình huống: keeps acomma bên trong một tag. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void keepsACommaInsideOneTag() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addParameter("ctag", "a,b");

		communityController.explore(firebaseUser, null, request, "members", 0, 12);

		verify(communityExploreService).explore(firebaseUser, null, List.of("a,b"), "members", 0, 12);
	}

	// Tình huống: reads repeated ctag parameters trong order. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void readsRepeatedCtagParametersInOrder() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.addParameter("ctag", "java", "graphs");

		communityController.explore(firebaseUser, "code", request, "newest", 1, 12);

		verify(communityExploreService).explore(firebaseUser, "code", List.of("java", "graphs"), "newest", 1, 12);
	}

	// Tình huống: passes an rỗng danh sách khi there là không ctag. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void passesAnEmptyListWhenThereIsNoCtag() {
		communityController.explore(firebaseUser, null, new MockHttpServletRequest(), "members", 0, 12);

		verify(communityExploreService).explore(firebaseUser, null, List.of(), "members", 0, 12);
	}
}
