package com.devclimb.post;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.membership;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.upload.Attachment;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.upload.AttachmentRequest;
import com.devclimb.upload.AttachmentType;
import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.reaction.ReactionService;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.role.RoleService;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.upload.PostAttachmentUploadService;

@ExtendWith(MockitoExtension.class)
class PostServiceTest {

	private static final int AUTHOR_ID = 1;
	private static final int COMMUNITY_ID = 10;
	private static final String IMAGE_URL = "https://cdn.example.com/posts/1/photo.png";
	private static final String FILE_URL = "https://cdn.example.com/posts/1/notes.pdf";

	@Mock
	private PostRepository postRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private CommunityAccessService communityAccessService;
	@Mock
	private RoleService roleService;
	@Mock
	private ReactionService reactionService;
	@Mock
	private AttachmentRepository attachmentRepository;
	@Mock
	private PostAttachmentUploadService postAttachmentUploadService;
	@Mock
	private AttachmentCleanupService attachmentCleanupService;
	@InjectMocks
	private PostService postService;

	private Community community;

	@BeforeEach
	void givenSignedInAuthorAndCommunity() {
		community = community(COMMUNITY_ID, "algorithms", true, 3);
		when(authenticationService.findCurrentUser(any())).thenReturn(user(AUTHOR_ID));
		when(communityRepository.findById(COMMUNITY_ID)).thenReturn(Optional.of(community));
	}

	private void givenActiveMember() {
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(AUTHOR_ID, COMMUNITY_ID))
				.thenReturn(true);
	}

	private void givenSavedPostGetsAnId() {
		when(postRepository.save(any(Post.class))).thenAnswer(call -> {
			Post post = call.getArgument(0);
			ReflectionTestUtils.setField(post, "id", 100);
			return post;
		});
	}

	private void givenUploadedUrlsAreOwnedByAuthor() {
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, IMAGE_URL)).thenReturn(true);
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, FILE_URL)).thenReturn(true);
	}

	private void givenUrlTypes() {
		when(postAttachmentUploadService.typeOfUploadedUrl(IMAGE_URL)).thenReturn(AttachmentType.IMAGE);
		when(postAttachmentUploadService.typeOfUploadedUrl(FILE_URL)).thenReturn(AttachmentType.FILE);
	}

	private CreatePostRequest request(AttachmentRequest... attachments) {
		return new CreatePostRequest("Title", "Body", List.of(attachments));
	}

	private AttachmentRequest image() {
		return new AttachmentRequest(IMAGE_URL, "photo.png", 1000);
	}

	private AttachmentRequest file() {
		return new AttachmentRequest(FILE_URL, "notes.pdf", 2000);
	}

	@Test
	void textOnlyPostIsSavedWithoutAnyAttachment() {
		givenActiveMember();
		givenSavedPostGetsAnId();

		PostDTO result = postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", "  Body  ", null));

		assertThat(result.content()).isEqualTo("Body");
		assertThat(result.images()).isEmpty();
		assertThat(result.files()).isEmpty();
		verifyNoInteractions(postAttachmentUploadService);
		verifyNoInteractions(communityAccessService);
	}

	@Test
	void memberWithoutAttachFilesPermissionCanAttachAnImage() {
		givenActiveMember();
		givenSavedPostGetsAnId();
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, IMAGE_URL)).thenReturn(true);
		when(postAttachmentUploadService.typeOfUploadedUrl(IMAGE_URL)).thenReturn(AttachmentType.IMAGE);

		postService.create(firebaseUser(), COMMUNITY_ID, request(image()));

		ArgumentCaptor<List<Attachment>> saved = ArgumentCaptor.forClass(List.class);
		verify(attachmentRepository).saveAll(saved.capture());
		assertThat(saved.getValue()).hasSize(1);
		assertThat(saved.getValue().get(0).getType()).isEqualTo(AttachmentType.IMAGE);
		assertThat(saved.getValue().get(0).getPostId()).isEqualTo(100);
		verifyNoInteractions(communityAccessService);
	}

	@Test
	void fileAttachmentNeedsAttachFilesPermissionAndIsSavedWhenAllowed() {
		givenActiveMember();
		givenSavedPostGetsAnId();
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, FILE_URL)).thenReturn(true);
		when(postAttachmentUploadService.typeOfUploadedUrl(FILE_URL)).thenReturn(AttachmentType.FILE);

		postService.create(firebaseUser(), COMMUNITY_ID, request(file()));

		verify(communityAccessService).requirePermission(AUTHOR_ID, COMMUNITY_ID, CommunityPermission.ATTACH_FILES);
		ArgumentCaptor<List<Attachment>> saved = ArgumentCaptor.forClass(List.class);
		verify(attachmentRepository).saveAll(saved.capture());
		Attachment attachment = saved.getValue().get(0);
		assertThat(attachment.getType()).isEqualTo(AttachmentType.FILE);
		assertThat(attachment.getName()).isEqualTo("notes.pdf");
		assertThat(attachment.getSize()).isEqualTo(2000L);
	}

	@Test
	void fileAttachmentWithoutPermissionIsRejectedAndThePostIsNotSaved() {
		givenActiveMember();
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, FILE_URL)).thenReturn(true);
		when(postAttachmentUploadService.typeOfUploadedUrl(FILE_URL)).thenReturn(AttachmentType.FILE);
		doThrow(new ApiException(ErrorCode.PERMISSION_DENIED)).when(communityAccessService).requirePermission(AUTHOR_ID,
				COMMUNITY_ID, CommunityPermission.ATTACH_FILES);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID, request(file())),
				ErrorCode.PERMISSION_DENIED);
		verify(postRepository, never()).save(any());
		verify(attachmentRepository, never()).saveAll(anyIterable());
	}

	@Test
	void imageAndFileTogetherAreRejectedWhenTheFileIsNotAllowed() {
		givenActiveMember();
		givenUploadedUrlsAreOwnedByAuthor();
		givenUrlTypes();
		doThrow(new ApiException(ErrorCode.PERMISSION_DENIED)).when(communityAccessService).requirePermission(AUTHOR_ID,
				COMMUNITY_ID, CommunityPermission.ATTACH_FILES);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID, request(image(), file())),
				ErrorCode.PERMISSION_DENIED);
		verify(postRepository, never()).save(any());
	}

	@Test
	void moreThanTenAttachmentsAreRejected() {
		givenActiveMember();
		List<AttachmentRequest> eleven = new ArrayList<>();
		for (int index = 0; index < 11; index++) {
			eleven.add(image());
		}

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest("T", "B", eleven)),
				ErrorCode.ATTACHMENT_LIMIT_REACHED);
		verify(postRepository, never()).save(any());
	}

	@Test
	void exactlyTenAttachmentsAreAccepted() {
		givenActiveMember();
		givenSavedPostGetsAnId();
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, IMAGE_URL)).thenReturn(true);
		when(postAttachmentUploadService.typeOfUploadedUrl(IMAGE_URL)).thenReturn(AttachmentType.IMAGE);
		List<AttachmentRequest> ten = new ArrayList<>();
		for (int index = 0; index < 10; index++) {
			ten.add(image());
		}

		postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest("T", "B", ten));

		ArgumentCaptor<List<Attachment>> saved = ArgumentCaptor.forClass(List.class);
		verify(attachmentRepository).saveAll(saved.capture());
		assertThat(saved.getValue()).hasSize(10);
	}

	@Test
	void urlThatWasNotUploadedByTheAuthorIsRejected() {
		givenActiveMember();
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, IMAGE_URL)).thenReturn(false);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID, request(image())),
				ErrorCode.ATTACHMENT_INVALID);
		verify(postRepository, never()).save(any());
	}

	@Test
	void urlOfAFileThatWasNeverUploadedIsRejected() {
		givenActiveMember();
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, IMAGE_URL)).thenReturn(true);
		doThrow(new ApiException(ErrorCode.ATTACHMENT_INVALID)).when(postAttachmentUploadService)
				.requireUploadedObject(IMAGE_URL);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID, request(image())),
				ErrorCode.ATTACHMENT_INVALID);
		verify(postRepository, never()).save(any());
	}

	@Test
	void attachmentWithNonPositiveSizeIsRejected() {
		givenActiveMember();
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, IMAGE_URL)).thenReturn(true);

		AttachmentRequest zeroSize = new AttachmentRequest(IMAGE_URL, "photo.png", 0);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID, request(zeroSize)),
				ErrorCode.ATTACHMENT_INVALID);
		verify(postRepository, never()).save(any());
	}

	@Test
	void blankAttachmentNameFallsBackToFile() {
		givenActiveMember();
		givenSavedPostGetsAnId();
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, IMAGE_URL)).thenReturn(true);
		when(postAttachmentUploadService.typeOfUploadedUrl(IMAGE_URL)).thenReturn(AttachmentType.IMAGE);

		postService.create(firebaseUser(), COMMUNITY_ID, request(new AttachmentRequest(IMAGE_URL, "  ", 10)));

		ArgumentCaptor<List<Attachment>> saved = ArgumentCaptor.forClass(List.class);
		verify(attachmentRepository).saveAll(saved.capture());
		assertThat(saved.getValue().get(0).getName()).isEqualTo("file");
	}

	@Test
	void nonMemberCannotPost() {
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(AUTHOR_ID, COMMUNITY_ID))
				.thenReturn(false);
		when(userCommunityRepository.findById(new UserCommunityId(AUTHOR_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID, request()), ErrorCode.NOT_A_MEMBER);
		verify(postRepository, never()).save(any());
	}

	@Test
	void bannedMemberCannotPost() {
		UserCommunity banned = membership(AUTHOR_ID, COMMUNITY_ID, false);
		banned.ban();
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(AUTHOR_ID, COMMUNITY_ID))
				.thenReturn(false);
		when(userCommunityRepository.findById(new UserCommunityId(AUTHOR_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(banned));

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID, request()), ErrorCode.USER_BANNED);
		verify(postRepository, never()).save(any());
	}

	@Test
	void memberWhoLeftCannotPost() {
		UserCommunity former = membership(AUTHOR_ID, COMMUNITY_ID, false);
		former.leave();
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(AUTHOR_ID, COMMUNITY_ID))
				.thenReturn(false);
		when(userCommunityRepository.findById(new UserCommunityId(AUTHOR_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(former));

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID, request()), ErrorCode.NOT_A_MEMBER);
	}

	@Test
	void emptyContentIsRejectedBeforeAnythingIsSaved() {
		givenActiveMember();

		assertErrorCode(
				() -> postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest("Title", "   ", List.of())),
				ErrorCode.POST_CONTENT_EMPTY);
		verify(postRepository, never()).save(any());
	}

	@Test
	void feedSplitsAttachmentsIntoImagesAndFiles() {
		PostDTO listed = new PostDTO(100, COMMUNITY_ID, AUTHOR_ID, "user1", null, "Title", "Body", null, null, false);
		when(postRepository.findFeedPage(any(), any(), any())).thenReturn(List.of(listed));
		Attachment imageAttachment = new Attachment(100, IMAGE_URL, AttachmentType.IMAGE, "photo.png", 1000L);
		Attachment fileAttachment = new Attachment(100, FILE_URL, AttachmentType.FILE, "notes.pdf", 2000L);
		when(attachmentRepository.findByPostIdInOrderByIdAsc(any()))
				.thenReturn(List.of(imageAttachment, fileAttachment));

		PostPageDTO page = postService.listFeed(firebaseUser(), COMMUNITY_ID, null);

		PostDTO post = page.posts().get(0);
		assertThat(post.images()).containsExactly(IMAGE_URL);
		assertThat(post.files()).hasSize(1);
		assertThat(post.files().get(0).name()).isEqualTo("notes.pdf");
		assertThat(post.files().get(0).size()).isEqualTo(2000L);
	}

	@Test
	void feedLoadsAttachmentsWithOneQueryForTheWholePage() {
		PostDTO first = new PostDTO(100, COMMUNITY_ID, AUTHOR_ID, "user1", null, "A", "Body", null, null, false);
		PostDTO second = new PostDTO(101, COMMUNITY_ID, AUTHOR_ID, "user1", null, "B", "Body", null, null, false);
		when(postRepository.findFeedPage(any(), any(), any())).thenReturn(List.of(first, second));

		postService.listFeed(firebaseUser(), COMMUNITY_ID, null);

		verify(attachmentRepository).findByPostIdInOrderByIdAsc(List.of(100, 101));
	}
}
