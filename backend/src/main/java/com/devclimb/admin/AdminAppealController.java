package com.devclimb.admin;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

@RestController
@RequestMapping("/api/admin/appeals")
public class AdminAppealController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final AdminAppealService appealService;

	public AdminAppealController(AdminAppealService appealService) {
		this.appealService = appealService;
	}

	@GetMapping
	public AdminPageDTO<AdminAppealDTO> list(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@RequestParam(defaultValue = "ALL") String status, @RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return appealService.list(firebaseUser, status, page, size);
	}

	@GetMapping("/pending-count")
	public long countPending(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser) {
		return appealService.countPending(firebaseUser);
	}

	@PatchMapping("/{appealId}/status")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void changeStatus(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer appealId, @RequestBody AdminAppealStatusRequest request) {
		appealService.changeStatus(firebaseUser, appealId, request);
	}
}
