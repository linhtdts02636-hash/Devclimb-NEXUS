package com.devclimb.home;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

@RestController
public class PostSearchController {

	private final PostSearchService postSearchService;

	public PostSearchController(PostSearchService postSearchService) {
		this.postSearchService = postSearchService;
	}

	// Đường dẫn cố định /search được Spring ưu tiên hơn /api/posts/{postId} của PostController.
	@GetMapping("/api/posts/search")
	public PostSearchResponse search(
			@RequestAttribute(FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE) AuthenticatedFirebaseUser firebaseUser,
			@RequestParam(name = "q", required = false) String text,
			@RequestParam(name = "tag", required = false) List<String> tags,
			@RequestParam(required = false) Integer before, @RequestParam(required = false) Integer limit) {
		return postSearchService.search(firebaseUser, text, tags, before, limit);
	}
}
