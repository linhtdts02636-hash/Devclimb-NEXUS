package com.devclimb.moderation;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.membership;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.post.Post;
import com.devclimb.post.PostRepository;
import com.devclimb.puzzle.Puzzle;
import com.devclimb.role.CommunityPermission;
import com.devclimb.upload.AttachmentCleanupService;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của cảnh báo dịch vụ bằng JUnit 5 và Mockito.
class WarnServiceTest {

	private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
	private static final int ACTOR_ID = 1;
	private static final int TARGET_ID = 2;
	private static final int COMMUNITY_ID = 10;
	private static final String COMMUNITY_NAME = "algorithms";

	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private CommunityWarnRepository communityWarnRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private CommunityAccessService communityAccessService;
	@Mock
	private BanService banService;
	@Mock
	private PostRepository postRepository;
	@Mock
	private UserRepository userRepository;
	@Mock
	private AttachmentCleanupService attachmentCleanupService;

	private WarnService warnService;
	private UserCommunity target;

	@BeforeEach
	void setUp() {
		warnService = new WarnService(communityRepository, communityWarnRepository, authenticationService,
				communityAccessService, banService, postRepository, userRepository, attachmentCleanupService,
				org.mockito.Mockito.mock(com.devclimb.notification.NotificationPublisher.class),
				Clock.fixed(NOW, ZoneOffset.UTC));
		target = membership(TARGET_ID, COMMUNITY_ID, false);
	}

	private void givenModeratorWarningMember(int maxWarns) {
		Community community = community(COMMUNITY_ID, COMMUNITY_NAME, true, maxWarns);
		when(authenticationService.findCurrentUser(any())).thenReturn(user(ACTOR_ID));
		when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME)).thenReturn(Optional.of(community));
		when(communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.WARN_MEMBERS)).thenReturn(target);
	}

	private void givenSavedWarnsReturnedAsGiven() {
		when(communityWarnRepository.save(any(CommunityWarn.class))).thenAnswer(call -> call.getArgument(0));
	}

	private void givenActiveWarnsBeforeThisOne(long activeWarns) {
		when(communityWarnRepository.countByCommunityIdAndUserIdAndEndDateAfter(COMMUNITY_ID, TARGET_ID, NOW))
				.thenReturn(activeWarns);
	}

	private Post givenPost(int postId, int communityId, int authorId, String title, String content) {
		Post post = new Post(user(authorId), community(communityId, "other", true, 3), title, content);
		ReflectionTestUtils.setField(post, "id", postId);
		when(postRepository.findById(postId)).thenReturn(Optional.of(post));
		return post;
	}

	// Tình huống: cảnh báo có thể point tại the bài viết của the warned thành viên. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void warnCanPointAtThePostOfTheWarnedMember() {
		givenModeratorWarningMember(3);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(0);
		givenPost(77, COMMUNITY_ID, TARGET_ID, "Buy cheap watches", "body");

		WarnDTO result = warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID,
				new WarnRequest("Spam", null, 77));

		assertThat(result.postId()).isEqualTo(77);
		assertThat(result.postTitle()).isEqualTo("Buy cheap watches");
	}

	// Tình huống: cảnh báo snapshots the bài viết nội dung và rồi xoá the bài viết. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void warnSnapshotsThePostContentAndThenDeletesThePost() {
		givenModeratorWarningMember(3);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(0);
		Post post = givenPost(77, COMMUNITY_ID, TARGET_ID, "Buy cheap watches", "full body of the post");

		WarnDTO result = warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID,
				new WarnRequest("Spam", null, 77));

		assertThat(result.postContent()).isEqualTo("full body of the post");
		InOrder order = inOrder(communityWarnRepository, attachmentCleanupService, postRepository);
		order.verify(communityWarnRepository).save(any(CommunityWarn.class));
		order.verify(attachmentCleanupService).removeFilesOfPost(77);
		order.verify(postRepository).delete(post);
	}

	// Tình huống: cảnh báo không có apost xoá nothing. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void warnWithoutAPostDeletesNothing() {
		givenModeratorWarningMember(3);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(0);

		WarnDTO result = warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("General", null));

		assertThat(result.postContent()).isNull();
		verify(postRepository, never()).delete(any(Post.class));
		verify(attachmentCleanupService, never()).removeFilesOfPost(any());
	}

	// Tình huống: bài puzzle discussion bài viết không có cộng đồng bị từ chối instead của crashing. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void puzzleDiscussionPostWithoutCommunityIsRejectedInsteadOfCrashing() {
		givenModeratorWarningMember(3);
		Post discussion = new Post(user(TARGET_ID), (Puzzle) null, "Hint", "body");
		ReflectionTestUtils.setField(discussion, "id", 90);
		when(postRepository.findById(90)).thenReturn(Optional.of(discussion));

		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID,
				new WarnRequest("Spam", null, 90)), ErrorCode.WARN_POST_INVALID);
		verify(communityWarnRepository, never()).save(any());
		verify(postRepository, never()).delete(any(Post.class));
	}

	// Tình huống: bình luận không có title dùng the start của its nội dung as the snapshot. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void commentWithoutTitleUsesTheStartOfItsContentAsTheSnapshot() {
		givenModeratorWarningMember(3);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(0);
		givenPost(78, COMMUNITY_ID, TARGET_ID, null, "x".repeat(300));

		WarnDTO result = warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID,
				new WarnRequest("Rude", null, 78));

		assertThat(result.postTitle()).hasSize(121).endsWith("…");
	}

	// Tình huống: cảnh báo không có apost keeps bài viết fields rỗng. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void warnWithoutAPostKeepsPostFieldsEmpty() {
		givenModeratorWarningMember(3);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(0);

		WarnDTO result = warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("General", null));

		assertThat(result.postId()).isNull();
		assertThat(result.postTitle()).isNull();
	}

	// Tình huống: bài viết written bằng someone else bị từ chối và nothing là saved. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void postWrittenBySomeoneElseIsRejectedAndNothingIsSaved() {
		givenModeratorWarningMember(3);
		givenPost(79, COMMUNITY_ID, 999, "Not theirs", "body");

		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID,
				new WarnRequest("Spam", null, 79)), ErrorCode.WARN_POST_INVALID);
		verify(communityWarnRepository, never()).save(any());
		verify(postRepository, never()).delete(any(Post.class));
	}

	// Tình huống: bài viết từ khác cộng đồng bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void postFromAnotherCommunityIsRejected() {
		givenModeratorWarningMember(3);
		givenPost(80, 555, TARGET_ID, "Elsewhere", "body");

		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID,
				new WarnRequest("Spam", null, 80)), ErrorCode.WARN_POST_INVALID);
		verify(communityWarnRepository, never()).save(any());
	}

	// Tình huống: không xác định bài viết bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void unknownPostIsRejected() {
		givenModeratorWarningMember(3);
		when(postRepository.findById(404)).thenReturn(Optional.empty());

		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID,
				new WarnRequest("Spam", null, 404)), ErrorCode.WARN_POST_INVALID);
	}

	// Tình huống: thành viên sees của mình đang hoạt động warnings có warner tên và bài viết. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void memberSeesOwnActiveWarningsWithWarnerNameAndPost() {
		Community community = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		when(authenticationService.findCurrentUser(any())).thenReturn(user(TARGET_ID));
		when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME)).thenReturn(Optional.of(community));
		CommunityWarn warn = new CommunityWarn(TARGET_ID, ACTOR_ID, COMMUNITY_ID, "Spam", NOW.minusSeconds(10),
				NOW.plusSeconds(1000), 77, "Buy cheap watches");
		when(communityWarnRepository.findByCommunityIdAndUserIdAndEndDateAfterOrderByStartDateDesc(COMMUNITY_ID,
				TARGET_ID, NOW)).thenReturn(List.of(warn));
		User warner = user(ACTOR_ID);
		ReflectionTestUtils.setField(warner, "name", "Mod Mary");
		when(userRepository.findAllById(any())).thenReturn(List.of(warner));

		List<WarnDTO> result = warnService.listMyActiveWarns(firebaseUser(), COMMUNITY_NAME);

		assertThat(result).hasSize(1);
		assertThat(result.get(0).warnerName()).isEqualTo("Mod Mary");
		assertThat(result.get(0).content()).isEqualTo("Spam");
		assertThat(result.get(0).postTitle()).isEqualTo("Buy cheap watches");
		verify(communityAccessService, never()).requirePermission(any(), any(), any());
	}

	// Tình huống: cảnh báo below the giới hạn không thực hiện cấm. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void warnBelowTheLimitDoesNotBan() {
		givenModeratorWarningMember(3);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(1);

		WarnDTO result = warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID,
				new WarnRequest("  Spam in the feed  ", null));

		assertThat(result.banned()).isFalse();
		assertThat(result.activeWarns()).isEqualTo(2);
		assertThat(result.maxWarns()).isEqualTo(3);
		assertThat(result.content()).isEqualTo("Spam in the feed");
		assertThat(result.warnerId()).isEqualTo(ACTOR_ID);
		verify(banService, never()).banMember(any());
	}

	// Tình huống: third cảnh báo có giới hạn của three still không thực hiện cấm. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void thirdWarnWithLimitOfThreeStillDoesNotBan() {
		givenModeratorWarningMember(3);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(2);

		WarnDTO result = warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Third", null));

		assertThat(result.activeWarns()).isEqualTo(3);
		assertThat(result.banned()).isFalse();
		verify(banService, never()).banMember(any());
	}

	// Tình huống: cảnh báo còn hiệu lực là counted trước the new cảnh báo là saved. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void activeWarnsAreCountedBeforeTheNewWarnIsSaved() {
		givenModeratorWarningMember(3);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(2);

		warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Third", null));

		// Đếm sau khi lưu sẽ tính warn mới hai lần vì query đếm tự flush bản ghi vừa lưu.
		InOrder order = inOrder(communityWarnRepository);
		order.verify(communityWarnRepository).countByCommunityIdAndUserIdAndEndDateAfter(COMMUNITY_ID, TARGET_ID, NOW);
		order.verify(communityWarnRepository).save(any(CommunityWarn.class));
	}

	// Tình huống: fourth cảnh báo có giới hạn của three bans the thành viên. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void fourthWarnWithLimitOfThreeBansTheMember() {
		givenModeratorWarningMember(3);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(3);

		WarnDTO result = warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Fourth", null));

		assertThat(result.activeWarns()).isEqualTo(4);
		assertThat(result.banned()).isTrue();
		verify(banService).banMember(target);
	}

	// Tình huống: chủ sở hữu có thể lower the giới hạn so the second cảnh báo bans. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void ownerCanLowerTheLimitSoTheSecondWarnBans() {
		givenModeratorWarningMember(1);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(1);

		WarnDTO result = warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Second", null));

		assertThat(result.banned()).isTrue();
		verify(banService).banMember(target);
	}

	// Tình huống: chỉ warnings đang hoạt động tại this moment là counted. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void onlyWarningsActiveAtThisMomentAreCounted() {
		givenModeratorWarningMember(3);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(0);

		warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Reason", null));

		// Cảnh cáo đã hết hạn bị loại vì truy vấn chỉ lấy endDate sau thời điểm hiện tại.
		verify(communityWarnRepository).countByCommunityIdAndUserIdAndEndDateAfter(COMMUNITY_ID, TARGET_ID, NOW);
	}

	// Tình huống: cảnh báo hết hạn sau the default ninety days. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void warnExpiresAfterTheDefaultNinetyDays() {
		givenModeratorWarningMember(3);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(0);

		WarnDTO result = warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Reason", null));

		assertThat(result.startDate()).isEqualTo(NOW);
		assertThat(result.endDate()).isEqualTo(NOW.plus(Duration.ofDays(90)));
	}

	// Tình huống: cảnh báo hết hạn sau the requested number của days. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void warnExpiresAfterTheRequestedNumberOfDays() {
		givenModeratorWarningMember(3);
		givenSavedWarnsReturnedAsGiven();
		givenActiveWarnsBeforeThisOne(0);

		WarnDTO result = warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Reason", 30));

		assertThat(result.endDate()).isEqualTo(NOW.plus(Duration.ofDays(30)));
	}

	// Tình huống: rỗng reason bị từ chối và nothing là saved. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void blankReasonIsRejectedAndNothingIsSaved() {
		givenModeratorWarningMember(3);

		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("   ", null)),
				ErrorCode.WARN_CONTENT_EMPTY);
		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest(null, null)),
				ErrorCode.WARN_CONTENT_EMPTY);
		verify(communityWarnRepository, never()).save(any());
	}

	// Tình huống: too long reason bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void tooLongReasonIsRejected() {
		givenModeratorWarningMember(3);
		String tooLong = "a".repeat(WarnService.MAXIMUM_CONTENT_LENGTH + 1);

		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest(tooLong, null)),
				ErrorCode.WARN_CONTENT_TOO_LONG);
		verify(communityWarnRepository, never()).save(any());
	}

	// Tình huống: duration bên ngoài một đến three hundred sixty năm days bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void durationOutsideOneToThreeHundredSixtyFiveDaysIsRejected() {
		givenModeratorWarningMember(3);

		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Reason", 0)),
				ErrorCode.WARN_DURATION_INVALID);
		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Reason", 366)),
				ErrorCode.WARN_DURATION_INVALID);
		verify(communityWarnRepository, never()).save(any());
	}

	// Tình huống: actor không có cảnh báo quyền bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void actorWithoutWarnPermissionIsRejected() {
		Community community = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		when(authenticationService.findCurrentUser(any())).thenReturn(user(ACTOR_ID));
		when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME)).thenReturn(Optional.of(community));
		when(communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.WARN_MEMBERS)).thenThrow(new ApiException(ErrorCode.PERMISSION_DENIED));

		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Reason", null)),
				ErrorCode.PERMISSION_DENIED);
		verify(communityWarnRepository, never()).save(any());
		verify(banService, never()).banMember(any());
	}

	// Tình huống: chủ sở hữu và bản thân được bảo vệ. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void ownerAndSelfAreProtected() {
		Community community = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		when(authenticationService.findCurrentUser(any())).thenReturn(user(ACTOR_ID));
		when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME)).thenReturn(Optional.of(community));
		when(communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.WARN_MEMBERS)).thenThrow(new ApiException(ErrorCode.MEMBER_PROTECTED));

		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Reason", null)),
				ErrorCode.MEMBER_PROTECTED);
		verify(communityWarnRepository, never()).save(any());
	}

	// Tình huống: former thành viên không thể be warned. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void formerMemberCannotBeWarned() {
		givenModeratorWarningMember(3);
		target.leave();

		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Reason", null)),
				ErrorCode.MEMBER_NOT_FOUND);
		verify(communityWarnRepository, never()).save(any());
	}

	// Tình huống: không xác định cộng đồng bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void unknownCommunityIsRejected() {
		when(authenticationService.findCurrentUser(any())).thenReturn(user(ACTOR_ID));
		when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME)).thenReturn(Optional.empty());

		assertErrorCode(() -> warnService.warn(firebaseUser(), COMMUNITY_NAME, TARGET_ID, new WarnRequest("Reason", null)),
				ErrorCode.COMMUNITY_NOT_FOUND);
	}

	// Tình huống: listing đang hoạt động warnings needs cảnh báo quyền và trả về chỉ đang hoạt động ones. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listingActiveWarningsNeedsWarnPermissionAndReturnsOnlyActiveOnes() {
		Community community = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		CommunityWarn warn = new CommunityWarn(TARGET_ID, ACTOR_ID, COMMUNITY_ID, "Reason", NOW.minusSeconds(60),
				NOW.plusSeconds(60));
		when(authenticationService.findCurrentUser(any())).thenReturn(user(ACTOR_ID));
		when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME)).thenReturn(Optional.of(community));
		when(communityWarnRepository.findByCommunityIdAndUserIdAndEndDateAfterOrderByStartDateDesc(COMMUNITY_ID,
				TARGET_ID, NOW)).thenReturn(List.of(warn));

		List<WarnDTO> result = warnService.listActiveWarns(firebaseUser(), COMMUNITY_NAME, TARGET_ID);

		verify(communityAccessService).requirePermission(ACTOR_ID, COMMUNITY_ID, CommunityPermission.WARN_MEMBERS);
		assertThat(result).hasSize(1);
		assertThat(result.get(0).content()).isEqualTo("Reason");
	}
}
