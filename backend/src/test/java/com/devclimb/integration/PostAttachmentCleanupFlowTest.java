package com.devclimb.integration;

import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.config.R2Properties;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.post.Post;
import com.devclimb.post.PostRepository;
import com.devclimb.post.PostService;
import com.devclimb.post.UpdatePostRequest;
import com.devclimb.puzzle.PuzzleRepository;
import com.devclimb.reaction.ReactionService;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.RoleService;
import com.devclimb.submission.SubmissionRepository;
import com.devclimb.support.NoOpTransactionManager;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.upload.PostAttachmentUploadService;

import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;

// KH-CS-04. PostService và AttachmentCleanupService là lớp thật; S3Client (R2) và repository là giả. Kiểm tra file trên
// R2 chỉ bị xoá sau khi giao dịch xoá bài commit, và chỉ với file nằm trong thư mục đính kèm của hệ thống.
@Tag("integration")
class PostAttachmentCleanupFlowTest {

	private static final int AUTHOR_ID = 1;
	private static final int COMMUNITY_ID = 10;
	private static final int POST_ID = 5;
	private static final String PUBLIC_BASE_URL = "https://cdn.example.com";
	private static final String OWNED_URL = PUBLIC_BASE_URL + "/posts/1/notes.pdf";
	private static final String ANOTHER_OWNED_URL = PUBLIC_BASE_URL + "/posts/1/diagram.png";
	private static final String FOREIGN_URL = "https://elsewhere.example.org/posts/1/notes.pdf";

	@Configuration
	@EnableTransactionManagement
	static class CleanupConfiguration {

		@Bean
		PlatformTransactionManager transactionManager() {
			return new NoOpTransactionManager();
		}

		@Bean
		R2Properties r2Properties() {
			return new R2Properties("account", "key", "secret", "devclimb-bucket", PUBLIC_BASE_URL);
		}

		@Bean
		S3Client s3Client() {
			return mock(S3Client.class);
		}

		@Bean
		AttachmentRepository attachmentRepository() {
			return mock(AttachmentRepository.class);
		}

		@Bean
		AttachmentCleanupService attachmentCleanupService(AttachmentRepository attachmentRepository,
				S3Client s3Client, R2Properties r2Properties) {
			return new AttachmentCleanupService(attachmentRepository, s3Client, r2Properties);
		}

		@Bean
		PostRepository postRepository() {
			return mock(PostRepository.class);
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
		PostService postService(PostRepository postRepository, AuthenticationService authenticationService,
				CommunityAccessService communityAccessService, AttachmentRepository attachmentRepository,
				AttachmentCleanupService attachmentCleanupService) {
			return new PostService(postRepository, mock(CommunityRepository.class),
					mock(UserCommunityRepository.class), mock(PuzzleRepository.class),
					mock(SubmissionRepository.class), authenticationService, communityAccessService,
					mock(RoleService.class), mock(ReactionService.class), attachmentRepository,
					mock(PostAttachmentUploadService.class), attachmentCleanupService,
					mock(NotificationPublisher.class));
		}
	}

	private AnnotationConfigApplicationContext context;
	private PostService postService;
	private S3Client s3Client;
	private TransactionTemplate transaction;
	private Post post;

	@BeforeEach
	void givenAPostWithTwoUploadedFilesAndOneForeignLink() {
		context = new AnnotationConfigApplicationContext(CleanupConfiguration.class);
		postService = context.getBean(PostService.class);
		s3Client = context.getBean(S3Client.class);
		transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
		reset(s3Client);

		post = new Post(user(AUTHOR_ID), community(COMMUNITY_ID, "algorithms", true, 3), "title", "content");
		ReflectionTestUtils.setField(post, "id", POST_ID);
		when(context.getBean(AuthenticationService.class).findCurrentUser(any())).thenReturn(user(AUTHOR_ID));
		when(context.getBean(PostRepository.class).findById(POST_ID)).thenReturn(Optional.of(post));
		when(context.getBean(AttachmentRepository.class).findUrlsByPostId(POST_ID))
				.thenReturn(List.of(OWNED_URL, ANOTHER_OWNED_URL, FOREIGN_URL));
	}

	@AfterEach
	void closeContext() {
		context.close();
	}

	private List<String> deletedObjectKeys() {
		ArgumentCaptor<Consumer<DeleteObjectRequest.Builder>> captor = consumerCaptor();
		verify(s3Client, org.mockito.Mockito.atLeast(0)).deleteObject(captor.capture());
		List<String> keys = new ArrayList<>();
		for (Consumer<DeleteObjectRequest.Builder> consumer : captor.getAllValues()) {
			DeleteObjectRequest.Builder builder = DeleteObjectRequest.builder();
			consumer.accept(builder);
			DeleteObjectRequest request = builder.build();
			assertThat(request.bucket()).isEqualTo("devclimb-bucket");
			keys.add(request.key());
		}
		return keys;
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static ArgumentCaptor<Consumer<DeleteObjectRequest.Builder>> consumerCaptor() {
		return (ArgumentCaptor) ArgumentCaptor.forClass(Consumer.class);
	}

	@Test
	void deletingAPostRemovesItsUploadedFilesFromR2AfterCommit() {
		transaction.executeWithoutResult(status -> {
			postService.delete(firebaseUser(), POST_ID);

			verifyNoInteractions(s3Client);
		});

		assertThat(deletedObjectKeys()).containsExactlyInAnyOrder("posts/1/notes.pdf", "posts/1/diagram.png");
		verify(context.getBean(PostRepository.class)).delete(post);
	}

	@Test
	void linksOutsideTheSystemUploadFolderAreNeverDeleted() {
		transaction.executeWithoutResult(status -> postService.delete(firebaseUser(), POST_ID));

		assertThat(deletedObjectKeys()).noneMatch(key -> key.contains("elsewhere"));
		assertThat(deletedObjectKeys()).hasSize(2);
	}

	@Test
	void rolledBackDeleteKeepsTheFilesBecauseThePostStillExists() {
		assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
			postService.delete(firebaseUser(), POST_ID);
			throw new IllegalStateException("delete rolled back");
		})).isInstanceOf(IllegalStateException.class);

		verify(s3Client, never()).deleteObject(anyConsumer());
	}

	@Test
	void failureToDeleteOneFileDoesNotBreakTheRequestOrSkipTheOthers() {
		when(s3Client.deleteObject(anyConsumer())).thenThrow(new RuntimeException("R2 unavailable"));

		transaction.executeWithoutResult(status -> postService.delete(firebaseUser(), POST_ID));

		assertThat(deletedObjectKeys()).hasSize(2);
	}

	@Test
	void postWithoutFilesTouchesNoR2Object() {
		when(context.getBean(AttachmentRepository.class).findUrlsByPostId(POST_ID)).thenReturn(List.of());

		transaction.executeWithoutResult(status -> postService.delete(firebaseUser(), POST_ID));

		verifyNoInteractions(s3Client);
	}

	// Lưu ý đối chiếu với mô tả test case: API sửa bài chỉ đổi tiêu đề và nội dung, không có đường đổi danh sách đính
	// kèm, nên sửa bài không được phép xoá file trên R2.
	@Test
	void editingAPostNeverTouchesItsFiles() {
		when(context.getBean(PostRepository.class).save(any(Post.class))).thenAnswer(call -> call.getArgument(0));

		transaction.executeWithoutResult(
				status -> postService.update(firebaseUser(), POST_ID, new UpdatePostRequest("new title", "new content")));

		verifyNoInteractions(s3Client);
		verify(context.getBean(AttachmentRepository.class), never()).findUrlsByPostId(POST_ID);
		verify(context.getBean(AttachmentRepository.class), never()).saveAll(anyCollection());
	}

	@SuppressWarnings({ "unchecked", "rawtypes" })
	private static Consumer<DeleteObjectRequest.Builder> anyConsumer() {
		return (Consumer) any(Consumer.class);
	}
}
