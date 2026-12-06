package com.devclimb.notification;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RestController;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

@RestController
public class NotificationSubscriptionController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final NotificationSubscriptionService subscriptionService;

	public NotificationSubscriptionController(NotificationSubscriptionService subscriptionService) {
		this.subscriptionService = subscriptionService;
	}

	@GetMapping("/api/users/{userId}/bell")
	public SubscriptionStatusDTO userBell(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer userId) {
		return subscriptionService.userBellStatus(firebaseUser, userId);
	}

	@PutMapping("/api/users/{userId}/bell")
	public SubscriptionStatusDTO ringUserBell(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer userId) {
		return subscriptionService.ringUserBell(firebaseUser, userId);
	}

	@DeleteMapping("/api/users/{userId}/bell")
	public SubscriptionStatusDTO muteUserBell(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer userId) {
		return subscriptionService.muteUserBell(firebaseUser, userId);
	}

	@GetMapping("/api/communities/{name}/subscription")
	public SubscriptionStatusDTO communitySubscription(
			@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser, @PathVariable String name) {
		return subscriptionService.communityStatus(firebaseUser, name);
	}

	@PutMapping("/api/communities/{name}/subscription")
	public SubscriptionStatusDTO subscribe(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable String name) {
		return subscriptionService.subscribeToCommunity(firebaseUser, name);
	}

	@DeleteMapping("/api/communities/{name}/subscription")
	public SubscriptionStatusDTO unsubscribe(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable String name) {
		return subscriptionService.unsubscribeFromCommunity(firebaseUser, name);
	}
}
