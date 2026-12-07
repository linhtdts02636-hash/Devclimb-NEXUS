package com.devclimb.notification;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.user.User;

@Service
public class NotificationService {

	private static final int PAGE_SIZE = 20;
	// Khoảng thời gian giao diện cho phép lọc; ALL (hoặc không truyền) là không giới hạn.
	private static final Map<String, Duration> RANGES = Map.of(
			"DAY", Duration.ofDays(1), "WEEK", Duration.ofDays(7), "MONTH", Duration.ofDays(30));

	private final NotificationRepository notificationRepository;
	private final AuthenticationService authenticationService;
	private final NotificationStreamRegistry streamRegistry;
	private final Clock clock;

	public NotificationService(NotificationRepository notificationRepository,
			AuthenticationService authenticationService, NotificationStreamRegistry streamRegistry, Clock clock) {
		this.notificationRepository = notificationRepository;
		this.authenticationService = authenticationService;
		this.streamRegistry = streamRegistry;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public NotificationPageDTO list(AuthenticatedFirebaseUser firebaseUser, Integer before, String category,
			boolean unreadOnly, String range) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		int beforeId = before == null ? Integer.MAX_VALUE : before;
		// Lấy dư một dòng để biết còn trang sau hay không mà không cần đếm.
		List<NotificationDTO> fetched = notificationRepository.findPage(user.getId(), beforeId, phrasesOf(category),
				unreadOnly, sinceOf(range), PageRequest.of(0, PAGE_SIZE + 1));
		boolean hasMore = fetched.size() > PAGE_SIZE;
		List<NotificationDTO> page = hasMore ? fetched.subList(0, PAGE_SIZE) : fetched;
		Integer nextCursor = hasMore ? page.get(page.size() - 1).id() : null;
		return new NotificationPageDTO(page, nextCursor);
	}

	@Transactional(readOnly = true)
	public long countUnread(AuthenticatedFirebaseUser firebaseUser) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		return notificationRepository.countByRecipientIdAndReadFalse(user.getId());
	}

	@Transactional
	public void markRead(AuthenticatedFirebaseUser firebaseUser, Integer notificationId) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		if (notificationRepository.markRead(notificationId, user.getId()) == 0) {
			throw new ApiException(ErrorCode.NOTIFICATION_NOT_FOUND);
		}
	}

	@Transactional
	public void markAllRead(AuthenticatedFirebaseUser firebaseUser) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		notificationRepository.markAllRead(user.getId());
	}

	public SseEmitter openStream(AuthenticatedFirebaseUser firebaseUser) {
		User user = authenticationService.findCurrentUser(firebaseUser);
		return streamRegistry.register(user.getId());
	}

	private List<String> phrasesOf(String category) {
		if (category == null || category.isBlank()) {
			return List.of();
		}
		try {
			return NotificationCategory.parse(category).phrases();
		} catch (IllegalArgumentException exception) {
			throw new ApiException(ErrorCode.INVALID_REQUEST);
		}
	}

	private Instant sinceOf(String range) {
		Duration duration = range == null ? null : RANGES.get(range.strip().toUpperCase());
		return duration == null ? Instant.EPOCH : clock.instant().minus(duration);
	}
}
