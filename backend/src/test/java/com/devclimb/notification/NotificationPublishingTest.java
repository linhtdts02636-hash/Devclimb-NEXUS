package com.devclimb.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import com.devclimb.community.CommunityRepository;
import com.devclimb.user.UserRepository;

// KH-U-02. Phần AFTER_COMMIT chạy trên một ApplicationContext thật với bộ quản lý giao dịch giả, để thấy đúng
// hành vi commit / rollback của @TransactionalEventListener mà không cần database.
@Tag("unit")
class NotificationPublishingTest {

	private static final int ACTOR_ID = 1;
	private static final int RECIPIENT_ID = 2;
	private static final int COMMUNITY_ID = 10;

	private static NotificationEvent mentionOfRecipient() {
		return NotificationEvent.mention(NotificationKind.MENTION, ACTOR_ID, List.of(RECIPIENT_ID), false, List.of(),
				List.of(), COMMUNITY_ID, 5);
	}

	// Bộ quản lý giao dịch tối thiểu: chỉ cần biết commit hay rollback để kích hoạt synchronization.
	static class NoOpTransactionManager extends AbstractPlatformTransactionManager {
		@Override
		protected Object doGetTransaction() {
			return new Object();
		}

		@Override
		protected void doBegin(Object transaction, TransactionDefinition definition) {
		}

		@Override
		protected void doCommit(DefaultTransactionStatus status) {
		}

		@Override
		protected void doRollback(DefaultTransactionStatus status) {
		}
	}

	@Configuration
	@EnableTransactionManagement
	static class PublisherConfiguration {
		@Bean
		PlatformTransactionManager transactionManager() {
			return new NoOpTransactionManager();
		}

		@Bean
		NotificationDispatcher dispatcher() {
			return mock(NotificationDispatcher.class);
		}

		@Bean
		NotificationPublisher publisher(org.springframework.context.ApplicationEventPublisher eventPublisher,
				NotificationDispatcher dispatcher) {
			return new NotificationPublisher(eventPublisher, dispatcher);
		}
	}

	private AnnotationConfigApplicationContext context;
	private NotificationPublisher publisher;
	private NotificationDispatcher dispatcher;
	private TransactionTemplate transaction;

	@BeforeEach
	void givenPublisherInASpringContext() {
		context = new AnnotationConfigApplicationContext(PublisherConfiguration.class);
		publisher = context.getBean(NotificationPublisher.class);
		dispatcher = context.getBean(NotificationDispatcher.class);
		reset(dispatcher);
		transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
	}

	@AfterEach
	void closeContext() {
		context.close();
	}

	@Test
	void eventIsNotDispatchedWhileTheTransactionIsStillOpen() {
		NotificationEvent event = mentionOfRecipient();

		transaction.executeWithoutResult(status -> {
			publisher.publish(event);
			verify(dispatcher, never()).dispatch(any());
		});

		verify(dispatcher).dispatch(event);
	}

	@Test
	void rolledBackTransactionNeverDispatches() {
		assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
			publisher.publish(mentionOfRecipient());
			throw new IllegalStateException("post failed");
		})).isInstanceOf(IllegalStateException.class);

		verify(dispatcher, never()).dispatch(any());
	}

	@Test
	void setRollbackOnlyAlsoSkipsDispatch() {
		transaction.executeWithoutResult((TransactionStatus status) -> {
			publisher.publish(mentionOfRecipient());
			status.setRollbackOnly();
		});

		verify(dispatcher, never()).dispatch(any());
	}

	@Test
	void publishingOutsideATransactionDispatchesImmediately() {
		NotificationEvent event = mentionOfRecipient();

		publisher.publish(event);

		verify(dispatcher).dispatch(event);
	}

	@Test
	void everyEventPublishedInOneCommittedTransactionIsDispatched() {
		NotificationEvent first = mentionOfRecipient();
		NotificationEvent second = NotificationEvent.toSubscribers(NotificationKind.NEW_POST, ACTOR_ID, List.of(),
				COMMUNITY_ID, 5, null, null);

		transaction.executeWithoutResult(status -> {
			publisher.publish(first);
			publisher.publish(second);
		});

		InOrder order = inOrder(dispatcher);
		order.verify(dispatcher).dispatch(first);
		order.verify(dispatcher).dispatch(second);
	}

	@Test
	void writerRunsInItsOwnTransaction() throws NoSuchMethodException {
		Method write = NotificationWriter.class.getMethod("write", List.class);

		Transactional transactional = write.getAnnotation(Transactional.class);

		assertThat(transactional).isNotNull();
		assertThat(transactional.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
	}

	@Test
	void writerReturnsEachSavedNotificationKeyedByItsRecipient() {
		NotificationRepository repository = mock(NotificationRepository.class);
		Notification forTwo = savedNotification(21, 2);
		Notification forThree = savedNotification(22, 3);
		NotificationDTO dtoForTwo = dto(21);
		NotificationDTO dtoForThree = dto(22);
		when(repository.saveAll(any())).thenReturn(List.of(forTwo, forThree));
		when(repository.findDtoById(21)).thenReturn(Optional.of(dtoForTwo));
		when(repository.findDtoById(22)).thenReturn(Optional.of(dtoForThree));

		Map<Integer, NotificationDTO> saved = new NotificationWriter(repository).write(List.of(forTwo, forThree));

		assertThat(saved).containsEntry(2, dtoForTwo).containsEntry(3, dtoForThree);
	}

	@Test
	void writerSkipsANotificationWhoseRowCannotBeReadBack() {
		NotificationRepository repository = mock(NotificationRepository.class);
		Notification missing = savedNotification(31, 2);
		when(repository.saveAll(any())).thenReturn(List.of(missing));
		when(repository.findDtoById(31)).thenReturn(Optional.empty());

		assertThat(new NotificationWriter(repository).write(List.of(missing))).isEmpty();
	}

	@Test
	void dispatcherPushesToTheRegistryOnlyAfterTheWriterSaved() {
		NotificationRepository repository = mock(NotificationRepository.class);
		NotificationWriter writer = mock(NotificationWriter.class);
		NotificationStreamRegistry registry = mock(NotificationStreamRegistry.class);
		UserRepository users = mock(UserRepository.class);
		CommunityRepository communities = mock(CommunityRepository.class);
		NotificationSubscriptionRepository subscriptions = mock(NotificationSubscriptionRepository.class);
		NotificationDTO saved = dto(41);
		when(users.findById(ACTOR_ID)).thenReturn(Optional.of(com.devclimb.support.TestData.user(ACTOR_ID)));
		when(communities.findById(COMMUNITY_ID))
				.thenReturn(Optional.of(com.devclimb.support.TestData.community(COMMUNITY_ID, "algorithms", true, 3)));
		when(writer.write(any())).thenReturn(Map.of(RECIPIENT_ID, saved));

		new NotificationDispatcher(repository, subscriptions, users, communities, writer, registry)
				.dispatch(mentionOfRecipient());

		InOrder order = inOrder(writer, registry);
		order.verify(writer).write(any());
		order.verify(registry).push(RECIPIENT_ID, saved);
	}

	@Test
	void aFailingWriterDoesNotPushOrBreakTheOriginalAction() {
		NotificationRepository repository = mock(NotificationRepository.class);
		NotificationWriter writer = mock(NotificationWriter.class);
		NotificationStreamRegistry registry = mock(NotificationStreamRegistry.class);
		UserRepository users = mock(UserRepository.class);
		CommunityRepository communities = mock(CommunityRepository.class);
		NotificationSubscriptionRepository subscriptions = mock(NotificationSubscriptionRepository.class);
		when(users.findById(ACTOR_ID)).thenReturn(Optional.of(com.devclimb.support.TestData.user(ACTOR_ID)));
		when(communities.findById(COMMUNITY_ID))
				.thenReturn(Optional.of(com.devclimb.support.TestData.community(COMMUNITY_ID, "algorithms", true, 3)));
		when(writer.write(any())).thenThrow(new IllegalStateException("database down"));

		new NotificationDispatcher(repository, subscriptions, users, communities, writer, registry)
				.dispatch(mentionOfRecipient());

		verify(registry, never()).push(any(), any());
	}

	private static Notification savedNotification(int id, int recipientId) {
		Notification notification = new Notification(recipientId, ACTOR_ID, "user1 mentioned you in a post", false, 5,
				COMMUNITY_ID, null, null);
		ReflectionTestUtils.setField(notification, "id", id);
		return notification;
	}

	private static NotificationDTO dto(int id) {
		return new NotificationDTO(id, "user1 mentioned you in a post", false, false, Instant.parse("2026-12-01T00:00:00Z"),
				ACTOR_ID, "user1", null, 5, COMMUNITY_ID, "algorithms", null, null);
	}
}
