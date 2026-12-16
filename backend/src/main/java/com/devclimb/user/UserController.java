package com.devclimb.user;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;
import com.devclimb.post.PostPageDTO;
import com.devclimb.post.PostService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/users")
public class UserController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final UserProfileService userProfileService;
	private final PostService postService;
	private final UserSearchService userSearchService;
	private final UserSettingsService userSettingsService;

	public UserController(
			UserProfileService userProfileService,
			PostService postService,
			UserSearchService userSearchService,
			UserSettingsService userSettingsService) {
		this.userProfileService = userProfileService;
		this.postService = postService;
		this.userSearchService = userSearchService;
		this.userSettingsService = userSettingsService;
	}

	// Tìm người dùng theo tên cho ô tìm kiếm toàn cục và trang /people.
	@GetMapping
	public List<UserSearchResultDTO> search(
			@RequestParam(defaultValue = "") String q,
			@RequestParam(defaultValue = "8") int size) {
		return userSearchService.search(q, size);
	}

	// Đặt trước "/{id}" để "me" không bị hiểu là id; trả những người mình đang theo dõi.
	@GetMapping("/me/following")
	public List<UserSearchResultDTO> getFollowedUsers(
			@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser) {
		return userProfileService.getFollowedUsers(firebaseUser);
	}

	@GetMapping("/{id}")
	public UserProfileDTO get(
			@PathVariable Integer id,
			@RequestAttribute(value = FIREBASE_USER, required = false) AuthenticatedFirebaseUser firebaseUser) {
		return userProfileService.getProfile(id, firebaseUser);
	}

	// Theo dõi người dùng khác
	@PostMapping("/{id}/follow")
	public FollowStatusDTO follow(
			@PathVariable Integer id,
			@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser) {
		return userProfileService.followUser(id, firebaseUser);
	}

	// Hủy theo dõi người dùng khác
	@DeleteMapping("/{id}/follow")
	public FollowStatusDTO unfollow(
			@PathVariable Integer id,
			@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser) {
		return userProfileService.unfollowUser(id, firebaseUser);
	}

	@GetMapping("/{id}/overview")
	public UserProfileOverviewDTO getOverview(
			@PathVariable Integer id,
			@RequestParam(required = false) Integer year) {
		return userProfileService.getOverview(id, year);
	}

	@GetMapping("/{id}/puzzles")
	public UserSolvedPuzzlePageDTO getSolvedPuzzles(
			@PathVariable Integer id,
			@RequestParam(defaultValue = "") String q,
			@RequestParam(defaultValue = "") String difficulty,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size) {
		return userProfileService.getSolvedPuzzles(id, q, difficulty, page, size);
	}

	@GetMapping("/{id}/contests")
	public UserContestPageDTO getContests(
			@PathVariable Integer id,
			@RequestParam(defaultValue = "") String q,
			@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "10") int size) {
		return userProfileService.getContests(id, q, page, size);
	}

	@GetMapping("/{id}/posts")
	public PostPageDTO getPosts(
			@PathVariable Integer id,
			@RequestParam(required = false) Integer before,
			@RequestAttribute(value = FIREBASE_USER, required = false) AuthenticatedFirebaseUser firebaseUser) {
		userProfileService.requireUserExists(id);
		return postService.listForUser(firebaseUser, id, before);
	}

	@PatchMapping("/me")
	public UserProfileDTO updateMe(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@Valid @RequestBody UpdateProfileRequest request) {
		return userProfileService.updateMyProfile(firebaseUser, request);
	}

	// Lấy danh sách cảnh cáo (hệ thống + cộng đồng) của chính người dùng hiện tại.
	@GetMapping("/me/warnings")
	public List<UserWarnDTO> getMyWarnings(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser) {
		return userSettingsService.getMyWarnings(firebaseUser);
	}

	// Đổi email người dùng hiện tại và đồng bộ lên Firebase Auth.
	@PatchMapping("/me/email")
	public UserDTO updateMyEmail(
			@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@Valid @RequestBody UpdateEmailRequest request) {
		return userSettingsService.updateMyEmail(firebaseUser, request);
	}

	// Tự vô hiệu hoá tài khoản (soft delete).
	@PostMapping("/me/deactivate")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deactivateMe(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser) {
		userSettingsService.deactivateMyAccount(firebaseUser);
	}
}
