package com.devclimb.user;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Trang profile công khai: nằm ngoài /api/* nên không đi qua FirebaseAuthenticationFilter.
@RestController
@RequestMapping("/public/users")
public class PublicUserController {

	private final UserProfileService userProfileService;

	public PublicUserController(UserProfileService userProfileService) {
		this.userProfileService = userProfileService;
	}

	@GetMapping("/{id}")
	public UserProfileDTO get(@PathVariable Integer id) {
		return userProfileService.getProfile(id);
	}
}
