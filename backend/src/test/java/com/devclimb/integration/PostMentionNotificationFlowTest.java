package com.devclimb.integration;

import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.notification.Notification;
import com.devclimb.notification.NotificationDTO;
import com.devclimb.notification.NotificationDispatcher;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.notification.NotificationRepository;
import com.devclimb.notification.NotificationStreamRegistry;
import com.devclimb.notification.NotificationSubscriptionRepository;
import com.devclimb.notification.NotificationWriter;
import com.devclimb.post.CreatePostRequest;
import com.devclimb.post.Post;
import com.devclimb.post.PostRepository;
import com.devclimb.post.PostService;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.reaction.ReactionService;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.role.RoleService;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.support.NoOpTransactionManager;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.upload.PostAttachmentUploadService;
import com.devclimb.user.UserRepository;

// KH-CS-01. PostService, NotificationPublisher, NotificationDispatcher, NotificationWriter và NotificationStreamRegistry
// là các lớp thật nối với nhau trong một ApplicationContext có giao dịch; chỉ phần truy cập database và R2 là giả.
@Tag("integration")
class PostMentionNotificationFlowTest {

	private static final int AUTHOR_ID = 1;
	private static final int COMMUNITY_ID = 10;
	private static final int POST_ID = 5;

	@Configuration
	@EnableTransactionManagement
	static class FlowConfiguration {

		@Bean
		PlatformTransactionManager transactionManager() {
			return new NoOpTransactionManager();
		}

		@Bean
		NotificationStreamRegistry streamRegistry() {
			return spy(new NotificationStreamRegistry());
		}

		@Bean
		NotificationWriter notificationWriter(NotificationRepository notificationRepository) {
			return new NotificationWriter(notificationRepository);
		}

		@Bean
		NotificationDispatcher dispatcher(NotificationRepository notificationRepository,
				NotificationSubscriptionRepository subscriptionRepository, UserRepository userRepository,
				CommunityRepository communityRepository, NotificationWriter notificationWriter,
				NotificationStreamRegistry streamRegistry) {
			return new NotificationDispatcher(notificationRepository, subscriptionRepository, userRepository,
					communityRepository, notificationWriter, streamRegistry);
		}

		@Bean
		NotificationPublisher publisher(ApplicationEventPublisher eventPublisher, NotificationDispatcher dispatcher) {
			return new NotificationPublisher(eventPublisher, dispatcher);
		}

		@Bean
		PostService postService(PostRepository postRepository, CommunityRepository communityRepository,
				UserCommunityRepository userCommunityRepository, PuzzleRepository puzzleRepository,
				SubmissionRepository submissionRepository, AuthenticationService authenticationService,
				CommunityAccessService communityAccessService, RoleService roleService,
				ReactionService reactionService, AttachmentRepository attachmentRepository,
				PostAttachmentUploadService postAttachmentUploadService,
				AttachmentCleanupService attachmentCleanupService, NotificationPublisher publisher) {
			return new PostService(postRepository, communityRepository, userCommunityRepository, puzzleRepository,
					submissionRepository, authenticationService, communityAccessService, roleService, reactionService,
					attachmentRepository, postAttachmentUploadService, attachmentCleanupService, publisher);
		}

		@Bean
		PostRepository postRepository() {
			return mock(PostRepository.class);
		}

		@Bean
		CommunityRepository communityRepository() {
			return mock(CommunityRepository.class);
		}

		@Bean
		UserCommunityRepository userCommunityRepository() {
			return mock(UserCommunityRepository.class);
		}

		@Bean
		PuzzleRepository puzzleRepository() {
			return mock(PuzzleRepository.class);
		}

		@Bean
		SubmissionRepository submissionRepository() {
			return mock(SubmissionRepository.class);
		}

		@Bean
		AuthenticationService authenticationService() {
			return mock(AuthenticationService.class);
		}

		@Bean
		CommunityAccessService communityAccessService() {
			return mock(CommunityAccessService.class);
		}

		@Bean
		RoleService roleService() {
			return mock(RoleService.class);
		}

		@Bean
		ReactionService reactionService() {
			return mock(ReactionService.class);
		}

		@Bean
		AttachmentRepository attachmentRepository() {
			return mock(AttachmentRepository.class);
		}

		@Bean
		PostAttachmentUploadService postAttachmentUploadService() {
			return mock(PostAttachmentUploadService.class);
		}

		@Bean
		AttachmentCleanupService attachmentCleanupService() {
			return mock(AttachmentCleanupService.class);
		}

		@Bean
		NotificationRepository notificationRepository() {
			return mock(NotificationRepository.class);
		}

		@Bean
		NotificationSubscriptionRepository subscriptionRepository() {
			return mock(NotificationSubscriptionRepository.class);
		}

		@Bean
		UserRepository userRepository() {
			return mock(UserRepository.class);
		}
	}

	private AnnotationConfigApplicationContext context;
	private PostService postService;
	private TransactionTemplate transaction;
	private NotificationRepository notificationRepository;
	private NotificationStreamRegistry streamRegistry;
	private final List<Notification> savedNotifications = new ArrayList<>();

	@BeforeEach
	void givenAMemberWhoMayMentionEveryone() {
		context = new AnnotationConfigApplicationContext(FlowConfiguration.class);
		postService = context.getBean(PostService.class);
		transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
		notificationRepository = context.getBean(NotificationRepository.class);
		streamRegistry = context.getBean(NotificationStreamRegistry.class);
		reset(streamRegistry);

		when(context.getBean(AuthenticationService.class).findCurrentUser(any())).thenReturn(user(AUTHOR_ID));
		when(context.getBean(CommunityRepository.class).findById(COMMUNITY_ID))
				.thenReturn(Optional.of(community(COMMUNITY_ID, "algorithms", true, 3)));
		when(context.getBean(UserCommunityRepository.class)
				.existsByIdUserIdAndIdCommunityIdAndMemberTrue(anyInt(), eq(COMMUNITY_ID))).thenReturn(true);
		when(context.getBean(CommunityAccessService.class).hasPermission(AUTHOR_ID, COMMUNITY_ID,
				CommunityPermission.MENTION_EVERYONE)).thenReturn(true);
		when(context.getBean(PostRepository.class).save(any(Post.class))).thenAnswer(invocation -> {
			Post post = invocation.getArgument(0);
			ReflectionTestUtils.setField(post, "id", POST_ID);
			return post;
		});
		when(context.getBean(UserRepository.class).findById(AUTHOR_ID)).thenReturn(Optional.of(user(AUTHOR_ID)));

		when(notificationRepository.findMemberIds(COMMUNITY_ID)).thenReturn(List.of(1, 2, 3, 4));
		// Thành viên 4 là tài khoản đã bị khoá nên bị loại khỏi tập người nhận mở rộng.
		when(notificationRepository.filterActiveUserIds(anyCollection())).thenAnswer(invocation -> {
			List<Integer> active = new ArrayList<>(invocation.<Collection<Integer>>getArgument(0));
			active.remove(Integer.valueOf(4));
			return active;
		});
		when(notificationRepository.saveAll(any())).thenAnswer(invocation -> {
			List<Notification> notifications = new ArrayList<>();
			invocation.<Iterable<Notification>>getArgument(0).forEach(notifications::add);
			int nextId = 100;
			for (Notification notification : notifications) {
				ReflectionTestUtils.setField(notification, "id", nextId++);
			}
			savedNotifications.addAll(notifications);
			return notifications;
		});
		when(notificationRepository.findDtoById(anyInt())).thenAnswer(invocation -> Optional.of(
				new NotificationDTO(invocation.getArgument(0), "user1 mentioned you", false, false,
						Instant.parse("2026-12-01T00:00:00Z"), AUTHOR_ID, "user1", null, POST_ID, COMMUNITY_ID,
						"algorithms", null, null)));
	}

	@AfterEach
	void closeContext() {
		context.close();
	}

	@Test
	void everyoneMentionCreatesOneNotificationPerActiveMemberAndPushesEachOne() {
		streamRegistry.register(2);

		transaction.executeWithoutResult(status -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest(null, "hello @[everyone](e:0)")));

		assertThat(savedNotifications).extracting(Notification::getRecipientId).containsExactlyInAnyOrder(2, 3);
		ArgumentCaptor<NotificationDTO> pushed = ArgumentCaptor.forClass(NotificationDTO.class);
		verify(streamRegistry).push(eq(2), pushed.capture());
		verify(streamRegistry).push(eq(3), any());
		verify(streamRegistry, never()).push(eq(AUTHOR_ID), any());
		verify(streamRegistry, never()).push(eq(4), any());
		assertThat(pushed.getValue().postId()).isEqualTo(POST_ID);
	}

	@Test
	void userMentionNotifiesOnlyTheMentionedMember() {
		transaction.executeWithoutResult(status -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest(null, "hi @[user3](u:3)")));

		assertThat(savedNotifications).extracting(Notification::getRecipientId).containsExactly(3);
		verify(streamRegistry).push(eq(3), any());
		verify(streamRegistry, never()).push(eq(2), any());
	}

	@Test
	void mentionAndEveryoneTogetherNotifyEachActiveMemberOnce() {
		transaction.executeWithoutResult(status -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest(null, "@[user2](u:2) and @[everyone](e:0)")));

		assertThat(savedNotifications).extracting(Notification::getRecipientId).containsExactlyInAnyOrder(2, 3);
	}

	@Test
	void nothingIsWrittenOrPushedUntilThePostTransactionCommits() {
		transaction.executeWithoutResult(status -> {
			postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest(null, "hi @[user3](u:3)"));

			verify(notificationRepository, never()).saveAll(any());
			verify(streamRegistry, never()).push(anyInt(), any());
		});

		verify(notificationRepository).saveAll(any());
		verify(streamRegistry).push(eq(3), any());
	}

	@Test
	void rolledBackPostLeavesNoNotificationAndNoPush() {
		assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
			postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest(null, "hi @[everyone](e:0)"));
			throw new IllegalStateException("later step failed");
		})).isInstanceOf(IllegalStateException.class);

		verify(notificationRepository, never()).saveAll(any());
		verify(streamRegistry, never()).push(anyInt(), any());
		assertThat(savedNotifications).isEmpty();
	}

	@Test
	void everyoneMentionWithoutPermissionIsRejectedAndNothingIsNotified() {
		when(context.getBean(CommunityAccessService.class).hasPermission(AUTHOR_ID, COMMUNITY_ID,
				CommunityPermission.MENTION_EVERYONE)).thenReturn(false);

		assertThatThrownBy(() -> transaction.executeWithoutResult(status -> postService.create(firebaseUser(),
				COMMUNITY_ID, new CreatePostRequest(null, "@[everyone](e:0)"))))
				.isInstanceOfSatisfying(ApiException.class,
						exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.MENTION_NOT_ALLOWED));

		verify(notificationRepository, never()).saveAll(any());
		verify(context.getBean(PostRepository.class), never()).save(any());
	}
}
