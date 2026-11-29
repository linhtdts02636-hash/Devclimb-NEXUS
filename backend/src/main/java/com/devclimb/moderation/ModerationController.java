package com.devclimb.moderation;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;
import com.devclimb.community.BannedMemberDTO;

@RestController
@RequestMapping("/api/communities/{name}")
public class ModerationController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final WarnService warnService;
	private final BanService banService;
	private final WarnLimitService warnLimitService;

	public ModerationController(WarnService warnService, BanService banService, WarnLimitService warnLimitService) {
		this.warnService = warnService;
		this.banService = banService;
		this.warnLimitService = warnLimitService;
	}

	@PostMapping("/members/{userId}/warnings")
	@ResponseStatus(HttpStatus.CREATED)
	public WarnDTO warn(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable String name, @PathVariable Integer userId, @RequestBody WarnRequest request) {
		return warnService.warn(firebaseUser, name, userId, request);
	}

	@GetMapping("/members/{userId}/warnings")
	public List<WarnDTO> listWarnings(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable String name, @PathVariable Integer userId) {
		return warnService.listActiveWarns(firebaseUser, name, userId);
	}

	@GetMapping("/warnings/mine")
	public List<WarnDTO> listMyWarnings(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable String name) {
		return warnService.listMyActiveWarns(firebaseUser, name);
	}

	@PostMapping("/members/{userId}/ban")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void ban(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable String name, @PathVariable Integer userId) {
		banService.ban(firebaseUser, name, userId);
	}

	@DeleteMapping("/members/{userId}/ban")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void unban(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable String name, @PathVariable Integer userId) {
		banService.unban(firebaseUser, name, userId);
	}

	@GetMapping("/bans")
	public List<BannedMemberDTO> listBans(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable String name) {
		return banService.listBanned(firebaseUser, name);
	}

	@GetMapping("/max-warns/over-limit")
	public List<OverLimitMemberDTO> listOverLimit(
			@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser, @PathVariable String name,
			@RequestParam Integer maxWarns) {
		return warnLimitService.listOverLimit(firebaseUser, name, maxWarns);
	}

	@PutMapping("/max-warns")
	public MaxWarnsChangeDTO changeMaxWarns(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable String name, @RequestBody ChangeMaxWarnsRequest request) {
		return warnLimitService.changeLimit(firebaseUser, name, request);
	}
}
