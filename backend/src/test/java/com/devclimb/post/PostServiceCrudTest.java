package com.devclimb.post;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.notification.NotificationEvent;
import com.devclimb.notification.NotificationKind;
import com.devclimb.notification.NotificationPublisher;
import com.devclimb.reaction.ReactionService;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.CommunityPermission;
import com.devclimb.role.RoleService;
import com.devclimb.upload.Attachment;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.upload.AttachmentRepository;
import com.devclimb.upload.AttachmentRequest;
import com.devclimb.upload.AttachmentType;
import com.devclimb.upload.PostAttachmentUploadService;

// Phủ phần CRUD còn thiếu của PostService: xem/sửa/ghim/xoá bài, phân trang feed,
// bài ghim, bài theo người dùng. Các test mention/attachment nằm trong PostServiceTest.
@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của bài viết dịch vụ CRUD bằng JUnit 5 và Mockito.
class PostServiceCrudTest {

	private static final int AUTHOR_ID = 1;
	private static final int OTHER_ID = 2;
	private static final int COMMUNITY_ID = 10;
	private static final int POST_ID = 100;
	private static final int PAGE_SIZE = 20;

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
	void setUp() {
		community = community(COMMUNITY_ID, "algorithms", true, 3);
		// lenient vì test xem bài ẩn danh không cần tra user hiện tại.
		lenient().when(authenticationService.findCurrentUser(any())).thenReturn(user(AUTHOR_ID));
		lenient().when(communityRepository.findById(COMMUNITY_ID)).thenReturn(Optional.of(community));
	}

	private Post post(int authorId, Community targetCommunity, int id) {
		Post post = new Post(user(authorId), targetCommunity, "Title", "Body");
		ReflectionTestUtils.setField(post, "id", id);
		return post;
	}

	private Post communityPost(int authorId) {
		return post(authorId, community, POST_ID);
	}

	private PostDTO dto(int id) {
		return new PostDTO(id, COMMUNITY_ID, AUTHOR_ID, "user1", null, "Title", "Body", null, null, false);
	}

	private void givenMember() {
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(AUTHOR_ID, COMMUNITY_ID))
				.thenReturn(true);
	}

	private void givenSavedPostReturnsArgument() {
		when(postRepository.save(any(Post.class))).thenAnswer(call -> call.getArgument(0));
	}

	// ---------- get ----------

	// Tình huống: lấy trả về bài viết trong công khai cộng đồng. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void get_returnsPostInPublicCommunity() {
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(communityPost(AUTHOR_ID)));

		PostDTO result = postService.get(firebaseUser(), POST_ID);

		assertThat(result.id()).isEqualTo(POST_ID);
		assertThat(result.content()).isEqualTo("Body");
	}

	// Tình huống: lấy thiếu bài viết ném không found. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void get_missingPostThrowsNotFound() {
		when(postRepository.findById(POST_ID)).thenReturn(Optional.empty());

		assertErrorCode(() -> postService.get(firebaseUser(), POST_ID), ErrorCode.POST_NOT_FOUND);
	}

	// Tình huống: lấy phản hồi là không exposed as astandalone bài viết. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void get_replyIsNotExposedAsAStandalonePost() {
		Post reply = communityPost(AUTHOR_ID);
		ReflectionTestUtils.setField(reply, "parent", communityPost(AUTHOR_ID));
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(reply));

		assertErrorCode(() -> postService.get(firebaseUser(), POST_ID), ErrorCode.POST_NOT_FOUND);
	}

	// Tình huống: lấy bài puzzle discussion không có standalone trang. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void get_puzzleDiscussionHasNoStandalonePage() {
		Post discussion = communityPost(AUTHOR_ID);
		ReflectionTestUtils.setField(discussion, "community", null);
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(discussion));

		assertErrorCode(() -> postService.get(firebaseUser(), POST_ID), ErrorCode.POST_NOT_FOUND);
	}

	// Tình huống: lấy riêng tư cộng đồng từ chối không thành viên. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void get_privateCommunityRejectsNonMember() {
		Community secret = community(COMMUNITY_ID, "secret", false, 3);
		when(communityRepository.findById(COMMUNITY_ID)).thenReturn(Optional.of(secret));
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(post(AUTHOR_ID, secret, POST_ID)));
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(AUTHOR_ID, COMMUNITY_ID))
				.thenReturn(false);
		when(userCommunityRepository.findById(new UserCommunityId(AUTHOR_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		assertErrorCode(() -> postService.get(firebaseUser(), POST_ID), ErrorCode.NOT_A_MEMBER);
	}

	// Tình huống: lấy riêng tư cộng đồng thành viên có thể đã đọc. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void get_privateCommunityMemberCanRead() {
		Community secret = community(COMMUNITY_ID, "secret", false, 3);
		when(communityRepository.findById(COMMUNITY_ID)).thenReturn(Optional.of(secret));
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(post(AUTHOR_ID, secret, POST_ID)));
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(AUTHOR_ID, COMMUNITY_ID))
				.thenReturn(true);

		PostDTO result = postService.get(firebaseUser(), POST_ID);

		assertThat(result.id()).isEqualTo(POST_ID);
	}

	// ---------- update ----------

	// Tình huống: cập nhật tác giả trims và lưu changed nội dung. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void update_authorTrimsAndSavesChangedContent() {
		Post existing = communityPost(AUTHOR_ID);
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(existing));
		givenSavedPostReturnsArgument();

		PostDTO result = postService.update(firebaseUser(), POST_ID,
				new UpdatePostRequest("  New title  ", "  New body  "));

		assertThat(result.title()).isEqualTo("New title");
		assertThat(existing.getTitle()).isEqualTo("New title");
		assertThat(existing.getContent()).isEqualTo("New body");
		verify(postRepository).save(existing);
	}

	// Tình huống: cập nhật unchanged nội dung không thực hiện lưu hoặc stamp. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void update_unchangedContentDoesNotSaveOrStamp() {
		Post existing = communityPost(AUTHOR_ID);
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(existing));

		postService.update(firebaseUser(), POST_ID, new UpdatePostRequest("Title", "Body"));

		verify(postRepository, never()).save(any(Post.class));
	}

	// Tình huống: cập nhật không tác giả là bị cấm. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void update_nonAuthorIsForbidden() {
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(communityPost(OTHER_ID)));

		assertErrorCode(() -> postService.update(firebaseUser(), POST_ID, new UpdatePostRequest("T", "B")),
				ErrorCode.POST_FORBIDDEN);
		verify(postRepository, never()).save(any(Post.class));
	}

	// Tình huống: cập nhật thiếu bài viết ném không found. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void update_missingPostThrowsNotFound() {
		when(postRepository.findById(POST_ID)).thenReturn(Optional.empty());

		assertErrorCode(() -> postService.update(firebaseUser(), POST_ID, new UpdatePostRequest("T", "B")),
				ErrorCode.POST_NOT_FOUND);
	}

	// Tình huống: cập nhật bài puzzle discussion không thể gain đề cập. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void update_puzzleDiscussionCannotGainMentions() {
		Post discussion = communityPost(AUTHOR_ID);
		ReflectionTestUtils.setField(discussion, "community", null);
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(discussion));

		assertErrorCode(
				() -> postService.update(firebaseUser(), POST_ID, new UpdatePostRequest("", "hi @[Bob](u:2)")),
				ErrorCode.MENTION_NOT_SUPPORTED);
	}

	// Tình huống: cập nhật cùng title có new nội dung still lưu. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void update_sameTitleWithNewContentStillSaves() {
		Post existing = communityPost(AUTHOR_ID);
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(existing));
		givenSavedPostReturnsArgument();

		postService.update(firebaseUser(), POST_ID, new UpdatePostRequest("Title", "Brand new body"));

		verify(postRepository).save(existing);
		assertThat(existing.getContent()).isEqualTo("Brand new body");
	}

	// Tình huống: cập nhật bài puzzle bài viết không có đề cập keeps working. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void update_puzzlePostWithoutMentionsKeepsWorking() {
		Post discussion = communityPost(AUTHOR_ID);
		ReflectionTestUtils.setField(discussion, "community", null);
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(discussion));

		// Bài puzzle không có mention thì được sửa bình thường (không đi qua kiểm tra quyền mention).
		postService.update(firebaseUser(), POST_ID, new UpdatePostRequest("Title", "Body"));

		verifyNoInteractions(communityAccessService);
	}

	// Tình huống: cập nhật từ chối title longer than255 characters. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void update_rejectsTitleLongerThan255Characters() {
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(communityPost(AUTHOR_ID)));

		assertErrorCode(
				() -> postService.update(firebaseUser(), POST_ID, new UpdatePostRequest("x".repeat(256), "Body")),
				ErrorCode.POST_TITLE_TOO_LONG);
	}

	// ---------- setPinned ----------

	// Tình huống: thiết lập được ghim requires ghim quyền và lưu the flag. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void setPinned_requiresPinPermissionAndSavesTheFlag() {
		Post existing = communityPost(AUTHOR_ID);
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(existing));
		givenSavedPostReturnsArgument();

		PostDTO result = postService.setPinned(firebaseUser(), POST_ID, true);

		verify(communityAccessService).requirePermission(AUTHOR_ID, COMMUNITY_ID, CommunityPermission.PIN_POSTS);
		assertThat(result.isPinned()).isTrue();
		assertThat(existing.isPinned()).isTrue();
	}

	// Tình huống: thiết lập được ghim bài puzzle discussion là bị cấm. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void setPinned_puzzleDiscussionIsForbidden() {
		Post discussion = communityPost(AUTHOR_ID);
		ReflectionTestUtils.setField(discussion, "community", null);
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(discussion));

		assertErrorCode(() -> postService.setPinned(firebaseUser(), POST_ID, true), ErrorCode.POST_FORBIDDEN);
		verifyNoInteractions(communityAccessService);
	}

	// Tình huống: thiết lập được ghim propagates quyền bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void setPinned_propagatesPermissionDenied() {
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(communityPost(AUTHOR_ID)));
		doThrow(new ApiException(ErrorCode.PERMISSION_DENIED)).when(communityAccessService)
				.requirePermission(AUTHOR_ID, COMMUNITY_ID, CommunityPermission.PIN_POSTS);

		assertErrorCode(() -> postService.setPinned(firebaseUser(), POST_ID, true), ErrorCode.PERMISSION_DENIED);
	}

	// ---------- delete ----------

	// Tình huống: xoá tác giả xoá các tệp và bản ghi không có thông báo. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void delete_authorRemovesFilesAndRowWithoutNotification() {
		Post existing = communityPost(AUTHOR_ID);
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(existing));

		postService.delete(firebaseUser(), POST_ID);

		verify(attachmentCleanupService).removeFilesOfPost(POST_ID);
		verify(postRepository).delete(existing);
		verifyNoInteractions(notificationPublisher);
	}

	// Tình huống: xoá moderator xoá nội dung và thông báo the tác giả. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void delete_moderatorRemovesContentAndNotifiesTheAuthor() {
		Post existing = communityPost(OTHER_ID);
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(existing));

		postService.delete(firebaseUser(), POST_ID);

		verify(communityAccessService).requirePermission(AUTHOR_ID, COMMUNITY_ID, CommunityPermission.REMOVE_CONTENT);
		ArgumentCaptor<NotificationEvent> published = ArgumentCaptor.forClass(NotificationEvent.class);
		verify(notificationPublisher).publish(published.capture());
		assertThat(published.getValue().kind()).isEqualTo(NotificationKind.CONTENT_REMOVED);
		assertThat(published.getValue().recipientIds()).containsExactly(OTHER_ID);
	}

	// Tình huống: xoá không tác giả trên bài puzzle bài viết là bị cấm. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void delete_nonAuthorOnPuzzlePostIsForbidden() {
		Post discussion = post(OTHER_ID, community, POST_ID);
		ReflectionTestUtils.setField(discussion, "community", null);
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(discussion));

		assertErrorCode(() -> postService.delete(firebaseUser(), POST_ID), ErrorCode.POST_FORBIDDEN);
		verifyNoInteractions(attachmentCleanupService);
	}

	// Tình huống: xoá moderator không có quyền keeps the bài viết. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void delete_moderatorWithoutPermissionKeepsThePost() {
		when(postRepository.findById(POST_ID)).thenReturn(Optional.of(communityPost(OTHER_ID)));
		doThrow(new ApiException(ErrorCode.PERMISSION_DENIED)).when(communityAccessService)
				.requirePermission(AUTHOR_ID, COMMUNITY_ID, CommunityPermission.REMOVE_CONTENT);

		assertErrorCode(() -> postService.delete(firebaseUser(), POST_ID), ErrorCode.PERMISSION_DENIED);
		verify(postRepository, never()).delete(any(Post.class));
	}

	// ---------- listFeed / listPinned / listForUser ----------

	// Tình huống: danh sách bảng tin trả về apage và cursor khi nhiều hơn rows exist. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listFeed_returnsAPageAndCursorWhenMoreRowsExist() {
		when(postRepository.findFeedPage(eq(COMMUNITY_ID), eq(Integer.MAX_VALUE), any(PageRequest.class)))
				.thenReturn(IntStream.range(0, PAGE_SIZE + 1).mapToObj(index -> dto(POST_ID + index)).toList());

		PostPageDTO page = postService.listFeed(firebaseUser(), COMMUNITY_ID, null);

		assertThat(page.posts()).hasSize(PAGE_SIZE);
		assertThat(page.nextCursor()).isEqualTo(POST_ID + PAGE_SIZE - 1);
	}

	// Tình huống: danh sách bảng tin không có cursor trên the cuối trang và honours trước id. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listFeed_hasNoCursorOnTheLastPageAndHonoursBeforeId() {
		when(postRepository.findFeedPage(eq(COMMUNITY_ID), eq(500), any(PageRequest.class)))
				.thenReturn(List.of(dto(POST_ID)));

		PostPageDTO page = postService.listFeed(firebaseUser(), COMMUNITY_ID, 500);

		assertThat(page.posts()).hasSize(1);
		assertThat(page.nextCursor()).isNull();
	}

	// Tình huống: danh sách bảng tin riêng tư cộng đồng từ chối không thành viên. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void listFeed_privateCommunityRejectsNonMember() {
		Community secret = community(COMMUNITY_ID, "secret", false, 3);
		when(communityRepository.findById(COMMUNITY_ID)).thenReturn(Optional.of(secret));
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(AUTHOR_ID, COMMUNITY_ID))
				.thenReturn(false);
		when(userCommunityRepository.findById(new UserCommunityId(AUTHOR_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		assertErrorCode(() -> postService.listFeed(firebaseUser(), COMMUNITY_ID, null), ErrorCode.NOT_A_MEMBER);
		verifyNoInteractions(postRepository);
	}

	// Tình huống: danh sách được ghim trả về được ghim bài viết cho readable cộng đồng. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listPinned_returnsPinnedPostsForReadableCommunity() {
		when(postRepository.findPinned(COMMUNITY_ID)).thenReturn(List.of(dto(POST_ID)));

		List<PostDTO> result = postService.listPinned(firebaseUser(), COMMUNITY_ID);

		assertThat(result).extracting(PostDTO::id).containsExactly(POST_ID);
	}

	// Tình huống: danh sách được ghim rỗng cộng đồng bỏ qua vai trò và reaction tra cứu. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listPinned_emptyCommunitySkipsRoleAndReactionLookup() {
		when(postRepository.findPinned(COMMUNITY_ID)).thenReturn(List.of());

		List<PostDTO> result = postService.listPinned(firebaseUser(), COMMUNITY_ID);

		assertThat(result).isEmpty();
		verifyNoInteractions(roleService, reactionService);
	}

	// Tình huống: danh sách cho người dùng honours the trước cursor. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listForUser_honoursTheBeforeCursor() {
		when(postRepository.findUserPosts(eq(OTHER_ID), eq(300), any(PageRequest.class)))
				.thenReturn(List.of(dto(POST_ID)));

		PostPageDTO page = postService.listForUser(firebaseUser(), OTHER_ID, 300);

		assertThat(page.posts()).hasSize(1);
		assertThat(page.nextCursor()).isNull();
	}

	// Tình huống: danh sách cho người dùng người xem vô danh loads bài viết không có my reactions. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listForUser_anonymousViewerLoadsPostsWithoutMyReactions() {
		when(postRepository.findUserPosts(eq(OTHER_ID), eq(Integer.MAX_VALUE), any(PageRequest.class)))
				.thenReturn(List.of(dto(POST_ID)));

		PostPageDTO page = postService.listForUser(null, OTHER_ID, null);

		assertThat(page.posts()).hasSize(1);
		verify(reactionService).summariesFor(List.of(POST_ID), null);
	}

	// Tình huống: danh sách cho người dùng rỗng trang bỏ qua reaction tra cứu. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listForUser_emptyPageSkipsReactionLookup() {
		when(postRepository.findUserPosts(eq(OTHER_ID), eq(Integer.MAX_VALUE), any(PageRequest.class)))
				.thenReturn(List.of());

		PostPageDTO page = postService.listForUser(firebaseUser(), OTHER_ID, null);

		assertThat(page.posts()).isEmpty();
		assertThat(page.nextCursor()).isNull();
		verifyNoInteractions(reactionService);
	}

	// Tình huống: danh sách cho người dùng trả về next cursor khi nhiều hơn rows exist. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listForUser_returnsNextCursorWhenMoreRowsExist() {
		when(postRepository.findUserPosts(eq(OTHER_ID), eq(Integer.MAX_VALUE), any(PageRequest.class)))
				.thenReturn(IntStream.range(0, PAGE_SIZE + 1).mapToObj(index -> dto(POST_ID + index)).toList());

		PostPageDTO page = postService.listForUser(firebaseUser(), OTHER_ID, null);

		assertThat(page.posts()).hasSize(PAGE_SIZE);
		assertThat(page.nextCursor()).isEqualTo(POST_ID + PAGE_SIZE - 1);
	}

	// ---------- create: validate bổ sung ----------

	// Tình huống: tạo từ chối title longer than255 characters. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void create_rejectsTitleLongerThan255Characters() {
		givenMember();

		assertErrorCode(
				() -> postService.create(firebaseUser(), COMMUNITY_ID,
						new CreatePostRequest("x".repeat(256), "Body", null)),
				ErrorCode.POST_TITLE_TOO_LONG);
		verify(postRepository, never()).save(any(Post.class));
	}

	// Tình huống: tạo truncates tệp đính kèm names to255 characters. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void create_truncatesAttachmentNamesTo255Characters() {
		givenMember();
		givenSavedPostReturnsArgument();
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, "https://cdn.example.com/a.png")).thenReturn(true);
		when(postAttachmentUploadService.typeOfUploadedUrl("https://cdn.example.com/a.png"))
				.thenReturn(AttachmentType.IMAGE);

		postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest("Title", "Body",
				List.of(new AttachmentRequest("https://cdn.example.com/a.png", "n".repeat(300), 10))));

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<Attachment>> saved = ArgumentCaptor.forClass(List.class);
		verify(attachmentRepository).saveAll(saved.capture());
		assertThat(saved.getValue().get(0).getName()).hasSize(255);
	}

	// Tình huống: tạo từ chối null tệp đính kèm entry. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void create_rejectsNullAttachmentEntry() {
		givenMember();

		assertErrorCode(
				() -> postService.create(firebaseUser(), COMMUNITY_ID,
						new CreatePostRequest("Title", "Body", Arrays.asList((AttachmentRequest) null))),
				ErrorCode.ATTACHMENT_INVALID);
		verify(postRepository, never()).save(any(Post.class));
	}

	// Tình huống: tạo từ chối nhiều hơn hơn hai mươi người dùng đề cập. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void create_rejectsMoreThanTwentyUserMentions() {
		givenMember();
		String content = IntStream.rangeClosed(1, 21)
				.mapToObj(index -> "@[User" + index + "](u:" + index + ")")
				.reduce((left, right) -> left + " " + right)
				.orElseThrow();

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", content, null)), ErrorCode.MENTION_TARGET_INVALID);
		verify(postRepository, never()).save(any(Post.class));
	}

	// Tình huống: tạo null nội dung bị từ chối và null title là stored as null. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void create_nullContentIsRejectedAndNullTitleIsStoredAsNull() {
		givenMember();

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", null, null)), ErrorCode.POST_CONTENT_EMPTY);

		givenSavedPostReturnsArgument();
		ArgumentCaptor<Post> saved = ArgumentCaptor.forClass(Post.class);
		postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest(null, "Body", null));
		verify(postRepository).save(saved.capture());
		assertThat(saved.getValue().getTitle()).isNull();
		assertThat(saved.getValue().getContent()).isEqualTo("Body");
	}

	// Tình huống: tạo rỗng hoặc null tệp đính kèm tên falls back đến tệp. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void create_blankOrNullAttachmentNameFallsBackToFile() {
		givenMember();
		givenSavedPostReturnsArgument();
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, "https://cdn.example.com/b.pdf")).thenReturn(true);
		when(postAttachmentUploadService.typeOfUploadedUrl("https://cdn.example.com/b.pdf"))
				.thenReturn(AttachmentType.FILE);
		when(postAttachmentUploadService.isOwnUploadedUrl(AUTHOR_ID, "https://cdn.example.com/c.pdf")).thenReturn(true);
		when(postAttachmentUploadService.typeOfUploadedUrl("https://cdn.example.com/c.pdf"))
				.thenReturn(AttachmentType.FILE);

		postService.create(firebaseUser(), COMMUNITY_ID, new CreatePostRequest("Title", "Body", List.of(
				new AttachmentRequest("https://cdn.example.com/b.pdf", null, 10),
				new AttachmentRequest("https://cdn.example.com/c.pdf", "   ", 10))));

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<Attachment>> saved = ArgumentCaptor.forClass(List.class);
		verify(attachmentRepository).saveAll(saved.capture());
		assertThat(saved.getValue()).extracting(Attachment::getName).containsExactly("file", "file");
	}

	// Tình huống: tạo có rỗng tệp đính kèm danh sách bỏ qua tệp đính kèm storage. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void create_withEmptyAttachmentListSkipsAttachmentStorage() {
		givenMember();
		givenSavedPostReturnsArgument();

		postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", "Body", List.of()));

		verify(attachmentRepository).saveAll(List.of());
		verifyNoInteractions(postAttachmentUploadService);
	}

	// Tình huống: tạo inactive cộng đồng bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void create_inactiveCommunityIsRejected() {
		Community inactive = community(COMMUNITY_ID, "old", true, 3);
		ReflectionTestUtils.setField(inactive, "active", false);
		when(communityRepository.findById(COMMUNITY_ID)).thenReturn(Optional.of(inactive));

		assertErrorCode(() -> postService.create(firebaseUser(), COMMUNITY_ID,
				new CreatePostRequest("Title", "Body", null)), ErrorCode.COMMUNITY_NOT_FOUND);
	}
}
