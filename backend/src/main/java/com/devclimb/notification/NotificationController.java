package com.devclimb.notification;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.common.security.FirebaseAuthenticationFilter;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

	private static final String FIREBASE_USER = FirebaseAuthenticationFilter.AUTHENTICATED_USER_ATTRIBUTE;

	private final NotificationService notificationService;

	public NotificationController(NotificationService notificationService) {
		this.notificationService = notificationService;
	}

	@GetMapping
	public NotificationPageDTO list(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@RequestParam(required = false) Integer before, @RequestParam(required = false) String category,
			@RequestParam(defaultValue = "false") boolean unread, @RequestParam(required = false) String range) {
		return notificationService.list(firebaseUser, before, category, unread, range);
	}

	@GetMapping("/unread-count")
	public Map<String, Long> unreadCount(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser) {
		return Map.of("count", notificationService.countUnread(firebaseUser));
	}

	@PostMapping("/{notificationId}/read")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void markRead(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser,
			@PathVariable Integer notificationId) {
		notificationService.markRead(firebaseUser, notificationId);
	}

	@PostMapping("/read-all")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void markAllRead(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser) {
		notificationService.markAllRead(firebaseUser);
	}

	// Luồng realtime. Giao diện mở bằng fetch có header Bearer vì EventSource không gửi được header.
	@GetMapping(path = "/stream", produces = "text/event-stream")
	public SseEmitter stream(@RequestAttribute(FIREBASE_USER) AuthenticatedFirebaseUser firebaseUser) {
		return notificationService.openStream(firebaseUser);
	}
}
