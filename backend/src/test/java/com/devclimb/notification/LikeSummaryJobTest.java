package com.devclimb.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
class LikeSummaryJobTest {

	private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");

	@Mock
	private NotificationRepository notificationRepository;
	@Mock
	private NotificationPublisher notificationPublisher;
	private LikeSummaryJob job;

	@BeforeEach
	void setUp() {
		job = new LikeSummaryJob(notificationRepository, notificationPublisher, Clock.fixed(NOW, ZoneOffset.UTC));
		lenient().when(notificationRepository.tryLockForScheduledJob(anyLong())).thenReturn(true);
	}

	@Test
	void publishesOneSummaryWithTheLikeCountInTheText() {
		when(notificationRepository.findPostsReadyForLikeSummary(any(), any()))
				.thenReturn(List.<Object[]>of(new Object[] { 5, 2, 10, 12L }));
		when(notificationRepository.existsForPostWithPhrase(5, NotificationKind.POST_LIKES.getPhrase()))
				.thenReturn(false);

		job.sendSummaries();

		ArgumentCaptor<NotificationEvent> captor = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher).publish(captor.capture());
		NotificationEvent event = captor.getValue();
		assertThat(event.recipientIds()).containsExactly(2);
		assertThat(event.kind().message(null, event.subject())).isEqualTo("Your post reached 12 likes after 7 hours");
	}

	@Test
	void skipsPostsThatAlreadyHaveASummary() {
		when(notificationRepository.findPostsReadyForLikeSummary(any(), any()))
				.thenReturn(List.<Object[]>of(new Object[] { 5, 2, 10, 12L }));
		when(notificationRepository.existsForPostWithPhrase(5, NotificationKind.POST_LIKES.getPhrase()))
				.thenReturn(true);

		job.sendSummaries();

		verify(notificationPublisher, never()).publish(any());
	}

	@Test
	void queryFailureIsSwallowedSoTheSchedulerKeepsRunning() {
		when(notificationRepository.findPostsReadyForLikeSummary(any(), any()))
				.thenThrow(new IllegalStateException("db down"));

		job.sendSummaries();

		verify(notificationPublisher, never()).publish(any());
	}

	// Hai phiên bản backend chạy chồng nhau khi phát hành: bên không giữ được khoá không được gửi gì.
	@Test
	void doesNothingWhenAnotherInstanceHoldsTheJobLock() {
		when(notificationRepository.tryLockForScheduledJob(anyLong())).thenReturn(false);

		job.sendSummaries();

		verify(notificationRepository, never()).findPostsReadyForLikeSummary(any(), any());
		verify(notificationPublisher, never()).publish(any());
	}
}
