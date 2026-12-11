package com.devclimb.notification;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
class NotificationServiceTest {

	private static final int USER_ID = 7;
	private static final Instant NOW = Instant.parse("2026-12-04T12:00:00Z");

	@Mock
	private NotificationRepository notificationRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private NotificationStreamRegistry streamRegistry;
	private NotificationService service;

	@BeforeEach
	void setUp() {
		service = new NotificationService(notificationRepository, authenticationService, streamRegistry,
				Clock.fixed(NOW, ZoneOffset.UTC));
		when(authenticationService.findCurrentUser(any())).thenReturn(user(USER_ID));
	}

	private static NotificationDTO dto(int id) {
		return new NotificationDTO(id, "text", false, false, NOW, null, null, null, null, null, null, null, null);
	}

	@Test
	void categoryBecomesItsPhraseListAndUnreadFlagIsForwarded() {
		when(notificationRepository.findPage(eq(USER_ID), anyInt(), any(), anyBoolean(), any(), any()))
				.thenReturn(List.of());

		service.list(firebaseUser(), null, "moderation", true, null);

		ArgumentCaptor<List<String>> phrases = ArgumentCaptor.captor();
		verify(notificationRepository).findPage(eq(USER_ID), eq(Integer.MAX_VALUE), phrases.capture(), eq(true),
				any(), any());
		assertThat(phrases.getValue()).isEqualTo(NotificationCategory.MODERATION.phrases());
	}

	@Test
	void missingCategoryMeansNoTypeFilter() {
		when(notificationRepository.findPage(eq(USER_ID), anyInt(), any(), anyBoolean(), any(), any()))
				.thenReturn(List.of());

		service.list(firebaseUser(), null, null, false, null);

		verify(notificationRepository).findPage(eq(USER_ID), anyInt(), eq(List.of()), eq(false), any(), any());
	}

	@Test
	void unknownCategoryIsRejected() {
		assertErrorCode(() -> service.list(firebaseUser(), null, "nonsense", false, null),
				ErrorCode.INVALID_REQUEST);
		verify(notificationRepository, never()).findPage(any(), anyInt(), any(), anyBoolean(), any(), any());
	}

	@Test
	void extraRowMeansAnotherPageExistsAndBecomesTheCursor() {
		List<NotificationDTO> rows = IntStream.rangeClosed(1, 21).map(index -> 100 - index).mapToObj(
				NotificationServiceTest::dto).toList();
		when(notificationRepository.findPage(eq(USER_ID), anyInt(), any(), anyBoolean(), any(), any()))
				.thenReturn(rows);

		NotificationPageDTO page = service.list(firebaseUser(), null, null, false, null);

		assertThat(page.notifications()).hasSize(20);
		assertThat(page.nextCursor()).isEqualTo(80);
	}

	@Test
	void markingSomeoneElsesNotificationFails() {
		when(notificationRepository.markRead(55, USER_ID)).thenReturn(0);

		assertErrorCode(() -> service.markRead(firebaseUser(), 55), ErrorCode.NOTIFICATION_NOT_FOUND);
	}
}
