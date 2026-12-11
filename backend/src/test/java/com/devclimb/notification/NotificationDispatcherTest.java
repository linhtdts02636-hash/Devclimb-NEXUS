package com.devclimb.notification;

import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.community.CommunityRepository;
import com.devclimb.user.UserRepository;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
class NotificationDispatcherTest {

	private static final int ACTOR_ID = 1;
	private static final int COMMUNITY_ID = 10;

	@Mock
	private NotificationRepository notificationRepository;
	@Mock
	private NotificationSubscriptionRepository subscriptionRepository;
	@Mock
	private UserRepository userRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private NotificationWriter notificationWriter;
	@Mock
	private NotificationStreamRegistry streamRegistry;
	@InjectMocks
	private NotificationDispatcher dispatcher;

	@SuppressWarnings("unchecked")
	private List<Notification> capturedWrite() {
		ArgumentCaptor<List<Notification>> captor = ArgumentCaptor.forClass(List.class);
		verify(notificationWriter).write(captor.capture());
		return captor.getValue();
	}

	@Test
	void directRecipientsNeverIncludeTheActorOrExcludedUsers() {
		when(userRepository.findById(ACTOR_ID)).thenReturn(Optional.of(user(ACTOR_ID)));
		when(notificationWriter.write(any())).thenReturn(Map.of());
		NotificationEvent event = new NotificationEvent(NotificationKind.MENTION, ACTOR_ID, List.of(ACTOR_ID, 2, 3),
				List.of(3), false, List.of(), false, COMMUNITY_ID, 5, null, null, null, List.of());

		dispatcher.dispatch(event);

		List<Notification> written = capturedWrite();
		assertThat(written).extracting(Notification::getRecipientId).containsExactly(2);
		assertThat(written.get(0).getContent()).isEqualTo("user1 mentioned you in a post");
	}

	@Test
	@SuppressWarnings("unchecked")
	void subscribersOfCommunityAndAuthorAreMergedWithoutDuplicates() {
		when(userRepository.findById(ACTOR_ID)).thenReturn(Optional.of(user(ACTOR_ID)));
		when(notificationRepository.findMemberIds(COMMUNITY_ID)).thenReturn(List.of(2, 3, 4));
		when(subscriptionRepository.findSubscriberIds(SubscriptionTarget.COMMUNITY, COMMUNITY_ID))
				.thenReturn(List.of(2, 3));
		when(subscriptionRepository.findSubscriberIds(SubscriptionTarget.USER, ACTOR_ID)).thenReturn(List.of(3, 4));
		when(notificationRepository.filterActiveUserIds(anyCollection()))
				.thenAnswer(call -> List.copyOf((Collection<Integer>) call.getArgument(0)));
		when(communityRepository.findById(COMMUNITY_ID))
				.thenReturn(Optional.of(community(COMMUNITY_ID, "algorithms", true, 3)));
		when(notificationWriter.write(any())).thenReturn(Map.of());

		dispatcher.dispatch(NotificationEvent.toSubscribers(NotificationKind.NEW_POST, ACTOR_ID, List.of(4),
				COMMUNITY_ID, 5, null, null));

		List<Notification> written = capturedWrite();
		assertThat(written).extracting(Notification::getRecipientId).containsExactlyInAnyOrder(2, 3);
		assertThat(written.get(0).getContent()).isEqualTo("user1 posted in c/algorithms");
	}

	@Test
	@SuppressWarnings("unchecked")
	void bellSubscriberOutsideAPrivateCommunityGetsNothing() {
		when(userRepository.findById(ACTOR_ID)).thenReturn(Optional.of(user(ACTOR_ID)));
		when(notificationRepository.findMemberIds(COMMUNITY_ID)).thenReturn(List.of(1, 2));
		when(subscriptionRepository.findSubscriberIds(SubscriptionTarget.COMMUNITY, COMMUNITY_ID))
				.thenReturn(List.of());
		when(subscriptionRepository.findSubscriberIds(SubscriptionTarget.USER, ACTOR_ID)).thenReturn(List.of(2, 9));
		when(communityRepository.findById(COMMUNITY_ID))
				.thenReturn(Optional.of(community(COMMUNITY_ID, "secret", false, 3)));
		when(notificationRepository.filterActiveUserIds(anyCollection()))
				.thenAnswer(call -> List.copyOf((Collection<Integer>) call.getArgument(0)));
		when(notificationWriter.write(any())).thenReturn(Map.of());

		dispatcher.dispatch(NotificationEvent.toSubscribers(NotificationKind.NEW_POST, ACTOR_ID, List.of(),
				COMMUNITY_ID, 5, null, null));

		assertThat(capturedWrite()).extracting(Notification::getRecipientId).containsExactly(2);
	}

	@Test
	@SuppressWarnings("unchecked")
	void communitySubscriberWhoLeftIsNoLongerNotified() {
		when(userRepository.findById(ACTOR_ID)).thenReturn(Optional.of(user(ACTOR_ID)));
		when(notificationRepository.findMemberIds(COMMUNITY_ID)).thenReturn(List.of(1, 2));
		when(subscriptionRepository.findSubscriberIds(SubscriptionTarget.COMMUNITY, COMMUNITY_ID))
				.thenReturn(List.of(2, 8));
		when(subscriptionRepository.findSubscriberIds(SubscriptionTarget.USER, ACTOR_ID)).thenReturn(List.of());
		when(communityRepository.findById(COMMUNITY_ID))
				.thenReturn(Optional.of(community(COMMUNITY_ID, "algorithms", true, 3)));
		when(notificationRepository.filterActiveUserIds(anyCollection()))
				.thenAnswer(call -> List.copyOf((Collection<Integer>) call.getArgument(0)));
		when(notificationWriter.write(any())).thenReturn(Map.of());

		dispatcher.dispatch(NotificationEvent.toSubscribers(NotificationKind.NEW_POST, ACTOR_ID, List.of(),
				COMMUNITY_ID, 5, null, null));

		assertThat(capturedWrite()).extracting(Notification::getRecipientId).containsExactly(2);
	}

	@Test
	@SuppressWarnings("unchecked")
	void holdersOfAnExcludedRoleAreRemoved() {
		when(userRepository.findById(ACTOR_ID)).thenReturn(Optional.of(user(ACTOR_ID)));
		when(notificationRepository.findMemberIds(COMMUNITY_ID)).thenReturn(List.of(2, 3));
		when(subscriptionRepository.findSubscriberIds(SubscriptionTarget.COMMUNITY, COMMUNITY_ID))
				.thenReturn(List.of(2, 3));
		when(subscriptionRepository.findSubscriberIds(SubscriptionTarget.USER, ACTOR_ID)).thenReturn(List.of());
		when(communityRepository.findById(COMMUNITY_ID))
				.thenReturn(Optional.of(community(COMMUNITY_ID, "algorithms", true, 3)));
		when(notificationRepository.filterActiveUserIds(anyCollection()))
				.thenAnswer(call -> List.copyOf((Collection<Integer>) call.getArgument(0)));
		when(notificationRepository.findMemberIdsWithRoles(COMMUNITY_ID, List.of(5))).thenReturn(List.of(3));
		when(notificationWriter.write(any())).thenReturn(Map.of());

		dispatcher.dispatch(NotificationEvent.toSubscribers(NotificationKind.NEW_POST, ACTOR_ID, List.of(),
				COMMUNITY_ID, 5, null, null).withExcludedRoles(List.of(5)));

		assertThat(capturedWrite()).extracting(Notification::getRecipientId).containsExactly(2);
	}

	@Test
	void nothingIsWrittenWhenThereAreNoRecipients() {
		dispatcher.dispatch(
				NotificationEvent.toUsers(NotificationKind.FOLLOW, ACTOR_ID, List.of(ACTOR_ID), null, null, null));

		verify(notificationWriter, never()).write(any());
	}

	@Test
	void failureWhileWritingDoesNotEscape() {
		when(userRepository.findById(ACTOR_ID)).thenReturn(Optional.of(user(ACTOR_ID)));
		when(notificationWriter.write(any())).thenThrow(new IllegalStateException("db down"));

		dispatcher.dispatch(NotificationEvent.toUsers(NotificationKind.FOLLOW, ACTOR_ID, List.of(2), null, null, null));

		verify(streamRegistry, never()).push(any(), any());
	}

	@Test
	void everyoneMentionReachesActiveMembersOnly() {
		when(userRepository.findById(ACTOR_ID)).thenReturn(Optional.of(user(ACTOR_ID)));
		when(notificationRepository.findMemberIds(COMMUNITY_ID)).thenReturn(List.of(1, 2, 3));
		when(notificationRepository.filterActiveUserIds(anyCollection())).thenReturn(List.of(1, 3));
		when(notificationWriter.write(any())).thenReturn(Map.of());
		NotificationEvent event = new NotificationEvent(NotificationKind.MENTION_EVERYONE, ACTOR_ID, List.of(),
				List.of(), true, List.of(), false, COMMUNITY_ID, 5, null, null, null, List.of());

		dispatcher.dispatch(event);

		assertThat(capturedWrite()).extracting(Notification::getRecipientId).containsExactly(3);
	}
}
