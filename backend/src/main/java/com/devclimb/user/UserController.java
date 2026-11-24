package com.devclimb.user;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/users")
public class UserController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final UserProfileService userProfileService;

	public UserController(UserProfileService userProfileService) {
		this.userProfileService = userProfileService;
	}

	@GetMapping("/{id}")
	public UserProfileDTO get(@PathVariable Integer id) {
		return userProfileService.getProfile(id);
	}

	@PatchMapping("/me")
	public UserProfileDTO updateMe(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@Valid @RequestBody UpdateProfileRequest request) {
		return userProfileService.updateMyProfile(firebaseUser, request);
	}
}
