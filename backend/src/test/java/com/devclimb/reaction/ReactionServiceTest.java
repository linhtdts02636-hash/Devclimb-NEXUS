package com.devclimb.reaction;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.post.Post;
import com.devclimb.post.PostRepository;
import com.devclimb.user.User;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của reaction dịch vụ bằng JUnit 5 và Mockito.
class ReactionServiceTest {

	@Mock
	private ReactionRepository reactionRepository;
	@Mock
	private PostRepository postRepository;
	@Mock
	private AuthenticationService authenticationService;

	@InjectMocks
	private ReactionService reactionService;

	private User viewer;

	@BeforeEach
	void setUp() {
		viewer = user(5);
	}

	// Tình huống: thiết lập reaction từ chối null loại và không gốc bài viết. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void setReaction_rejectsNullTypeAndNonRootPosts() {
		when(authenticationService.findCurrentUser(any())).thenReturn(viewer);

		assertErrorCode(() -> reactionService.setReaction(firebaseUser(), 10, null), ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> reactionService.setReaction(firebaseUser(), 10, new SetReactionRequest(null)),
				ErrorCode.INVALID_REQUEST);

		when(postRepository.findById(10)).thenReturn(Optional.empty());
		assertErrorCode(
				() -> reactionService.setReaction(firebaseUser(), 10, new SetReactionRequest(ReactionType.LIKE)),
				ErrorCode.POST_NOT_FOUND);

		Post reply = mock(Post.class);
		when(reply.getParent()).thenReturn(mock(Post.class));
		when(postRepository.findById(11)).thenReturn(Optional.of(reply));
		assertErrorCode(
				() -> reactionService.setReaction(firebaseUser(), 11, new SetReactionRequest(ReactionType.LIKE)),
				ErrorCode.POST_NOT_FOUND);
	}

	// Tình huống: thiết lập reaction và xoá reaction cập nhật và trả về tổng hợp. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void setReaction_andRemoveReaction_updateAndReturnSummary() {
		when(authenticationService.findCurrentUser(any())).thenReturn(viewer);
		Post rootPost = mock(Post.class);
		when(rootPost.getParent()).thenReturn(null);
		when(postRepository.findById(10)).thenReturn(Optional.of(rootPost));

		when(reactionRepository.countByPostIds(List.of(10)))
				.thenReturn(List.<Object[]>of(new Object[] { 10, 3L, 1L }));
		Reaction myReaction = mock(Reaction.class);
		when(myReaction.getId()).thenReturn(new ReactionId(10, 5));
		when(myReaction.getType()).thenReturn(ReactionType.LIKE);
		when(reactionRepository.findByUserIdAndPostIds(5, List.of(10))).thenReturn(List.of(myReaction));

		ReactionSummaryDTO added = reactionService.setReaction(firebaseUser(), 10,
				new SetReactionRequest(ReactionType.LIKE));

		verify(reactionRepository).upsert(10, 5, "LIKE");
		assertThat(added.upvotes()).isEqualTo(3L);
		assertThat(added.downvotes()).isEqualTo(1L);
		assertThat(added.myReaction()).isEqualTo(ReactionType.LIKE);

		when(reactionRepository.findByUserIdAndPostIds(5, List.of(10))).thenReturn(List.of());
		ReactionSummaryDTO removed = reactionService.removeReaction(firebaseUser(), 10);
		verify(reactionRepository).deleteByPostAndUser(10, 5);
		assertThat(removed.myReaction()).isNull();
	}

	// Tình huống: summaries cho xử lý dữ liệu đầu vào rỗng và người xem vô danh. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void summariesFor_handlesEmptyInputAndAnonymousViewer() {
		assertThat(reactionService.summariesFor(List.of(), 5)).isEmpty();
		assertThat(reactionService.summariesFor(null, 5)).isEmpty();

		when(reactionRepository.countByPostIds(List.of(1, 2))).thenReturn(List.<Object[]>of(new Object[] { 1, 2L, 0L }));

		Map<Integer, ReactionSummaryDTO> result = reactionService.summariesFor(List.of(1, 2), null);
		assertThat(result.get(1).upvotes()).isEqualTo(2L);
		assertThat(result.get(2)).isEqualTo(ReactionSummaryDTO.empty());
	}

	// Tình huống: thiết lập reaction chuyển like sang dislike cập nhật the cùng bản ghi loại. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void setReaction_switchingLikeToDislike_updatesTheSameRowType() {
		when(authenticationService.findCurrentUser(any())).thenReturn(viewer);
		Post rootPost = mock(Post.class);
		when(postRepository.findById(10)).thenReturn(Optional.of(rootPost));
		when(reactionRepository.countByPostIds(List.of(10)))
				.thenReturn(List.<Object[]>of(new Object[] { 10, 3L, 1L }));

		when(reactionRepository.findByUserIdAndPostIds(5, List.of(10)))
				.thenReturn(List.of(new Reaction(10, 5, ReactionType.LIKE)));
		ReactionSummaryDTO liked = reactionService.setReaction(firebaseUser(), 10,
				new SetReactionRequest(ReactionType.LIKE));
		assertThat(liked.myReaction()).isEqualTo(ReactionType.LIKE);
		assertThat(liked.upvotes()).isEqualTo(3L);

		// Đổi sang DISLIKE là cập nhật đúng dòng (post_id, user_id), không tạo thêm.
		when(reactionRepository.findByUserIdAndPostIds(5, List.of(10)))
				.thenReturn(List.of(new Reaction(10, 5, ReactionType.DISLIKE)));
		ReactionSummaryDTO disliked = reactionService.setReaction(firebaseUser(), 10,
				new SetReactionRequest(ReactionType.DISLIKE));
		assertThat(disliked.myReaction()).isEqualTo(ReactionType.DISLIKE);
		assertThat(disliked.downvotes()).isEqualTo(1L);

		InOrder order = inOrder(reactionRepository);
		order.verify(reactionRepository).upsert(10, 5, "LIKE");
		order.verify(reactionRepository).upsert(10, 5, "DISLIKE");
	}

	// Tình huống: xoá reaction không có existing reaction là lặp lại không đổi. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void removeReaction_withoutExistingReactionIsIdempotent() {
		when(authenticationService.findCurrentUser(any())).thenReturn(viewer);
		Post rootPost = mock(Post.class);
		when(postRepository.findById(10)).thenReturn(Optional.of(rootPost));
		when(reactionRepository.countByPostIds(List.of(10))).thenReturn(List.of());
		when(reactionRepository.findByUserIdAndPostIds(5, List.of(10))).thenReturn(List.of());

		ReactionSummaryDTO summary = reactionService.removeReaction(firebaseUser(), 10);

		verify(reactionRepository).deleteByPostAndUser(10, 5);
		assertThat(summary).isEqualTo(ReactionSummaryDTO.empty());
	}

	// Tình huống: xoá reaction từ chối phản hồi bài viết. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void removeReaction_rejectsReplyPosts() {
		when(authenticationService.findCurrentUser(any())).thenReturn(viewer);
		Post reply = mock(Post.class);
		when(reply.getParent()).thenReturn(mock(Post.class));
		when(postRepository.findById(11)).thenReturn(Optional.of(reply));

		assertErrorCode(() -> reactionService.removeReaction(firebaseUser(), 11), ErrorCode.POST_NOT_FOUND);
		verify(reactionRepository, never()).deleteByPostAndUser(any(), any());
	}

	// Tình huống: summaries cho maps null counters đến không và deduplicates ids. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void summariesFor_mapsNullCountersToZeroAndDeduplicatesIds() {
		when(reactionRepository.countByPostIds(List.of(1, 1, 2)))
				.thenReturn(List.<Object[]>of(new Object[] { 1, null, null }));
		when(reactionRepository.findByUserIdAndPostIds(5, List.of(1, 1, 2))).thenReturn(List.of());

		Map<Integer, ReactionSummaryDTO> result = reactionService.summariesFor(List.of(1, 1, 2), 5);

		assertThat(result).hasSize(2);
		assertThat(result.get(1).upvotes()).isZero();
		assertThat(result.get(1).downvotes()).isZero();
		assertThat(result.get(2)).isEqualTo(ReactionSummaryDTO.empty());
	}

	// Tình huống: summaries cho người xem vô danh never loads my reactions. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void summariesFor_anonymousViewerNeverLoadsMyReactions() {
		when(reactionRepository.countByPostIds(List.of(3))).thenReturn(List.of());

		Map<Integer, ReactionSummaryDTO> result = reactionService.summariesFor(List.of(3), null);

		assertThat(result.get(3)).isEqualTo(ReactionSummaryDTO.empty());
		verify(reactionRepository, never()).findByUserIdAndPostIds(any(), any());
	}

	// Tình huống: tổng hợp cho single bài viết defaults đến rỗng khi không số lượng bản ghi. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void summaryFor_singlePostDefaultsToEmptyWhenNoCountRow() {
		when(reactionRepository.countByPostIds(List.of(7))).thenReturn(List.of());
		when(reactionRepository.findByUserIdAndPostIds(5, List.of(7))).thenReturn(List.of());

		assertThat(reactionService.summaryFor(7, 5)).isEqualTo(ReactionSummaryDTO.empty());
	}
}
