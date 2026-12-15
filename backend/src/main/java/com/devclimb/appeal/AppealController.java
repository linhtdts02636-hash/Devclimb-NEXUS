package com.devclimb.appeal;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

@RestController
@RequestMapping("/api/appeals")
public class AppealController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final AppealService appealService;

	public AppealController(AppealService appealService) {
		this.appealService = appealService;
	}

	@GetMapping("/mine")
	public List<MyWarnDTO> mine(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser) {
		return appealService.listMine(firebaseUser);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public void create(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@RequestBody CreateAppealRequest request) {
		appealService.create(firebaseUser, request);
	}
}
