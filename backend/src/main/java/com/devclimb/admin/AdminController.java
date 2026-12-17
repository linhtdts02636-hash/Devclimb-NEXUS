package com.devclimb.admin;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
import com.devclimb.community.DeleteCommunityRequest;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final AdminModerationService moderationService;
	private final AdminStatsService statsService;

	public AdminController(AdminModerationService moderationService, AdminStatsService statsService) {
		this.moderationService = moderationService;
		this.statsService = statsService;
	}

	@GetMapping("/stats/overview")
	public AdminOverviewDTO overview(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser) {
		// Tổng nhanh cho sidebar; số liệu tổng thể không dựng chuỗi trend theo ngày.
		return statsService.overview(firebaseUser);
	}

	@GetMapping("/stats/timeseries")
	public List<TimeseriesPointDTO> timeseries(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@RequestParam String metric, @RequestParam(defaultValue = "30") int days) {
		return statsService.timeseries(firebaseUser, metric, days);
	}

	@GetMapping("/users")
	public AdminPageDTO<AdminUserDTO> listUsers(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@RequestParam(defaultValue = "") String query, @RequestParam(defaultValue = "all") String status,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return moderationService.listUsers(firebaseUser, query, status, page, size);
	}

	@GetMapping("/users/{userId}/warnings")
	public List<AdminWarnDTO> listUserWarnings(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer userId) {
		return moderationService.listUserWarnings(firebaseUser, userId);
	}

	@PostMapping("/users/{userId}/warnings")
	@ResponseStatus(HttpStatus.CREATED)
	public AdminWarnResultDTO warnUser(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer userId, @RequestBody AdminWarnRequest request) {
		return moderationService.warnUser(firebaseUser, userId, request);
	}

	@PostMapping("/users/{userId}/ban")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void banUser(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer userId, @RequestBody AdminBanRequest request) {
		moderationService.banUser(firebaseUser, userId, request);
	}

	@DeleteMapping("/users/{userId}/ban")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void unbanUser(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer userId) {
		moderationService.unbanUser(firebaseUser, userId);
	}

	@GetMapping("/communities")
	public AdminPageDTO<AdminCommunityDTO> listCommunities(
			@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@RequestParam(defaultValue = "") String query, @RequestParam(defaultValue = "all") String status,
			@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
		return moderationService.listCommunities(firebaseUser, query, status, page, size);
	}

	@GetMapping("/communities/{communityId}/warnings")
	public List<AdminWarnDTO> listCommunityWarnings(
			@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser, @PathVariable Integer communityId) {
		return moderationService.listCommunityWarnings(firebaseUser, communityId);
	}

	@PostMapping("/communities/{communityId}/warnings")
	@ResponseStatus(HttpStatus.CREATED)
	public AdminWarnResultDTO warnCommunity(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer communityId, @RequestBody AdminWarnRequest request) {
		return moderationService.warnCommunity(firebaseUser, communityId, request);
	}

	@PostMapping("/communities/{communityId}/ban")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void banCommunity(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer communityId, @RequestBody AdminBanRequest request) {
		moderationService.banCommunity(firebaseUser, communityId, request);
	}

	@DeleteMapping("/communities/{communityId}/ban")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void unbanCommunity(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer communityId) {
		moderationService.unbanCommunity(firebaseUser, communityId);
	}

	@DeleteMapping("/communities/{communityId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteCommunity(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer communityId, @RequestBody DeleteCommunityRequest request) {
		moderationService.deleteCommunity(firebaseUser, communityId, request);
	}
}
