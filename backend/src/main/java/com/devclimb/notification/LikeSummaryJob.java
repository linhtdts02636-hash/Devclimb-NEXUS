package com.devclimb.notification;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// Bảy giờ sau khi đăng, tác giả nhận một thông báo cho biết bài có bao nhiêu lượt thích (nếu có ít nhất một).
@Component
public class LikeSummaryJob {

	private static final Logger LOGGER = LoggerFactory.getLogger(LikeSummaryJob.class);
	private static final Duration SUMMARY_DELAY = Duration.ofHours(7);
	// Chỉ xét bài từ 7 đến 31 giờ tuổi: bài cũ hơn đã qua giờ cần báo, tránh bắn hàng loạt thông báo cho bài cũ
	// ngay lần chạy đầu tiên sau khi triển khai.
	private static final Duration PROCESSING_WINDOW = Duration.ofHours(24);
	private static final long JOB_LOCK_KEY = 7_001L;

	private final NotificationRepository notificationRepository;
	private final NotificationPublisher notificationPublisher;
	private final Clock clock;

	public LikeSummaryJob(NotificationRepository notificationRepository, NotificationPublisher notificationPublisher,
			Clock clock) {
		this.notificationRepository = notificationRepository;
		this.notificationPublisher = notificationPublisher;
		this.clock = clock;
	}

	@Scheduled(fixedDelay = 300_000, initialDelay = 60_000)
	@Transactional(readOnly = true)
	public void sendSummaries() {
		try {
			if (!notificationRepository.tryLockForScheduledJob(JOB_LOCK_KEY)) {
				return;
			}
			Instant olderThan = clock.instant().minus(SUMMARY_DELAY);
			List<Object[]> rows = notificationRepository.findPostsReadyForLikeSummary(olderThan,
					olderThan.minus(PROCESSING_WINDOW));
			for (Object[] row : rows) {
				Integer postId = ((Number) row[0]).intValue();
				if (notificationRepository.existsForPostWithPhrase(postId, NotificationKind.POST_LIKES.getPhrase())) {
					continue;
				}
				Integer authorId = ((Number) row[1]).intValue();
				Integer communityId = ((Number) row[2]).intValue();
				String likeCount = String.valueOf(((Number) row[3]).longValue());
				notificationPublisher.publish(NotificationEvent.toUsers(NotificationKind.POST_LIKES, null,
						List.of(authorId), communityId, postId, likeCount));
			}
		} catch (RuntimeException exception) {
			LOGGER.error("Like summary job failed", exception);
		}
	}
}
