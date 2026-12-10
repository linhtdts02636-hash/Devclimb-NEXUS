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
import com.devclimb.notification.NotificationEvent;
import com.devclimb.notification.NotificationKind;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.reaction.ReactionService;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.role.RoleService;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.upload.PostAttachmentUploadService;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của bài viết dịch vụ bằng JUnit 5 và Mockito.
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
	@Mock
	private NotificationPublisher notificationPublisher;
	@InjectMocks
	private PostService postService;

	private Community community;

	@BeforeEach
	void givenSignedInAuthorAndCommunity() {
		community = community(COMMUNITY_ID, "algorithms", true, 3);
		when(authenticationService.findCurrentUser(any())).thenReturn(user(AUTHOR_ID));
		org.mockito.Mockito.lenient().when(communityRepository.findById(COMMUNITY_ID)).thenReturn(Optional.of(community));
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

	// Tình huống: thành viên có thể mention khác thành viên không có broadcast quyền. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void memberCanMentionAnotherMemberWithoutBroadcastPermission() {
		givenActiveMember();
		givenSavedPostGetsAnId();
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(7, COMMUNITY_ID))
				.thenReturn(true);

		postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest("Title", "hi @[An](u:7)", null));

		ArgumentCaptor<NotificationEvent> published = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher, org.mockito.Mockito.atLeastOnce()).publish(published.capture());
		assertThat(published.getAllValues()).anySatisfy(event -> {
			assertThat(event.kind()).isEqualTo(NotificationKind.MENTION);
			assertThat(event.recipientIds()).containsExactly(7);
		});
		verifyNoInteractions(communityAccessService);
	}

	// Tình huống: mentioning everyone không có quyền bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void mentioningEveryoneWithoutPermissionIsRejected() {
		givenActiveMember();
		when(communityAccessService.hasPermission(AUTHOR_ID, COMMUNITY_ID, CommunityPermission.MENTION_EVERYONE))
				.thenReturn(false);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", "@[everyone](e:0) hello", null)), ErrorCode.MENTION_NOT_ALLOWED);
		verifyNoInteractions(notificationPublisher);
	}

	// Tình huống: mentioning everyone có quyền gửi một everyone event và không new bài viết event. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void mentioningEveryoneWithPermissionSendsOneEveryoneEventAndNoNewPostEvent() {
		givenActiveMember();
		givenSavedPostGetsAnId();
		when(communityAccessService.hasPermission(AUTHOR_ID, COMMUNITY_ID, CommunityPermission.MENTION_EVERYONE))
				.thenReturn(true);

		postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest("Title", "@[everyone](e:0)", null));

		ArgumentCaptor<NotificationEvent> published = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher).publish(published.capture());
		assertThat(published.getValue().kind()).isEqualTo(NotificationKind.MENTION_EVERYONE);
		assertThat(published.getValue().everyone()).isTrue();
	}

	// Tình huống: mentioning anon thành viên bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void mentioningANonMemberIsRejected() {
		givenActiveMember();
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(99, COMMUNITY_ID))
				.thenReturn(false);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", "@[Bob](u:99)", null)), ErrorCode.MENTION_TARGET_INVALID);
	}

	// Tình huống: editing apost không thể thêm amention that creating would từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void editingAPostCannotAddAMentionThatCreatingWouldReject() {
		Post existing = new Post(user(AUTHOR_ID), community, null, "plain");
		ReflectionTestUtils.setField(existing, "id", 100);
		when(postRepository.findById(100)).thenReturn(Optional.of(existing));

		assertErrorCode(() -> postService.update(firebaseUser(), 100,
				new com.devclimb.post.UpdatePostRequest("", "now @[Bob](u:99)")), ErrorCode.MENTION_TARGET_INVALID);
		verify(postRepository, never()).save(any(Post.class));
	}

	// Tình huống: editing apost không thể thêm everyone không có quyền. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void editingAPostCannotAddEveryoneWithoutPermission() {
		Post existing = new Post(user(AUTHOR_ID), community, null, "plain");
		ReflectionTestUtils.setField(existing, "id", 100);
		when(postRepository.findById(100)).thenReturn(Optional.of(existing));
		when(communityAccessService.hasPermission(AUTHOR_ID, COMMUNITY_ID, CommunityPermission.MENTION_EVERYONE))
				.thenReturn(false);

		assertErrorCode(() -> postService.update(firebaseUser(), 100,
				new com.devclimb.post.UpdatePostRequest("", "@[everyone](e:0)")), ErrorCode.MENTION_NOT_ALLOWED);
	}

	// Tình huống: vai trò holders who got the vai trò mention là excluded từ the new bài viết event. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void roleHoldersWhoGotTheRoleMentionAreExcludedFromTheNewPostEvent() {
		givenActiveMember();
		givenSavedPostGetsAnId();
		when(communityAccessService.hasPermission(AUTHOR_ID, COMMUNITY_ID, CommunityPermission.MENTION_EVERYONE))
				.thenReturn(true);

		postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest("Title", "@[Mods](r:5) look", null));

		ArgumentCaptor<NotificationEvent> published = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher, org.mockito.Mockito.atLeastOnce()).publish(published.capture());
		assertThat(published.getAllValues()).filteredOn(event -> event.kind() == NotificationKind.NEW_POST)
				.singleElement().satisfies(event -> assertThat(event.excludedRoleIds()).containsExactly(5));
	}

	// Tình huống: văn bản chỉ bài viết là saved không có any tệp đính kèm. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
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

	// Tình huống: thành viên không có attach các tệp quyền có thể attach an ảnh. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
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

	// Tình huống: tệp tệp đính kèm needs attach các tệp quyền và là saved khi được phép. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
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

	// Tình huống: tệp tệp đính kèm không có quyền bị từ chối và the bài viết là không saved. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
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

	// Tình huống: ảnh và tệp together bị từ chối khi the tệp là không được phép. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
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

	// Tình huống: nhiều hơn hơn ten tệp đính kèm bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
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

	// Tình huống: exactly ten tệp đính kèm được chấp nhận. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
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

	// Tình huống: URL that đã không uploaded bằng the tác giả bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void urlThatWasNotUploadedByTheAuthorIsRejected() {
		givenActiveMember();
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, IMAGE_URL)).thenReturn(false);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID, request(image())),
				ErrorCode.ATTACHMENT_INVALID);
		verify(postRepository, never()).save(any());
	}

	// Tình huống: URL của afile that đã never uploaded bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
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

	// Tình huống: tệp đính kèm có không positive kích thước bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void attachmentWithNonPositiveSizeIsRejected() {
		givenActiveMember();
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, IMAGE_URL)).thenReturn(true);

		AttachmentRequest zeroSize = new AttachmentRequest(IMAGE_URL, "photo.png", 0);

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID, request(zeroSize)),
				ErrorCode.ATTACHMENT_INVALID);
		verify(postRepository, never()).save(any());
	}

	// Tình huống: rỗng tệp đính kèm tên falls back đến tệp. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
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

	// Tình huống: không thành viên không thể bài viết. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void nonMemberCannotPost() {
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(AUTHOR_ID, COMMUNITY_ID))
				.thenReturn(false);
		when(userCommunityRepository.findById(new UserCommunityId(AUTHOR_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID, request()), ErrorCode.NOT_A_MEMBER);
		verify(postRepository, never()).save(any());
	}

	// Tình huống: bị cấm thành viên không thể bài viết. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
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

	// Tình huống: thành viên who left không thể bài viết. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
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

	// Tình huống: rỗng nội dung bị từ chối trước anything là saved. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void emptyContentIsRejectedBeforeAnythingIsSaved() {
		givenActiveMember();

		assertErrorCode(
				() -> postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest("Title", "   ", List.of())),
				ErrorCode.POST_CONTENT_EMPTY);
		verify(postRepository, never()).save(any());
	}

	// Tình huống: bảng tin splits tệp đính kèm into images và các tệp. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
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

	// Tình huống: bảng tin loads tệp đính kèm có một truy vấn cho the toàn bộ trang. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void feedLoadsAttachmentsWithOneQueryForTheWholePage() {
		PostDTO first = new PostDTO(100, COMMUNITY_ID, AUTHOR_ID, "user1", null, "A", "Body", null, null, false);
		PostDTO second = new PostDTO(101, COMMUNITY_ID, AUTHOR_ID, "user1", null, "B", "Body", null, null, false);
		when(postRepository.findFeedPage(any(), any(), any())).thenReturn(List.of(first, second));

		postService.listFeed(firebaseUser(), COMMUNITY_ID, null);

		verify(attachmentRepository).findByPostIdInOrderByIdAsc(List.of(100, 101));
	}
}
