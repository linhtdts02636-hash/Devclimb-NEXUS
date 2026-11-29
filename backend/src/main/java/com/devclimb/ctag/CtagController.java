package com.devclimb.ctag;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

@RestController
public class CtagController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final CtagService ctagService;

	public CtagController(CtagService ctagService) {
		this.ctagService = ctagService;
	}

	// Danh mục tag kèm số community đang dùng, dùng cho ô tìm kiếm trong modal.
	@GetMapping("/api/community-tags")
	public List<CtagDTO> listTags(@RequestParam(required = false) String search) {
		return ctagService.listTags(search);
	}

	@GetMapping("/api/communities/{name}/tags")
	public List<CtagDTO> listCommunityTags(
			@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable String name) {
		return ctagService.listCommunityTags(firebaseUser, name);
	}

	// Thay toàn bộ tag của community. Chỉ owner được gọi.
	@PutMapping("/api/communities/{name}/tags")
	public List<CtagDTO> updateCommunityTags(
			@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable String name, @RequestBody UpdateCommunityTagsRequest request) {
		return ctagService.updateCommunityTags(firebaseUser, name, request);
	}
}
