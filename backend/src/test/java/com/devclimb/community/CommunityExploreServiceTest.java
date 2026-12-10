package com.devclimb.community;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.ctag.CtagCommunityRepository;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của khám phá cộng đồng dịch vụ bằng JUnit 5 và Mockito.
class CommunityExploreServiceTest {

	private static final int USER_ID = 5;

	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private CtagCommunityRepository ctagCommunityRepository;
	@Mock
	private AuthenticationService authenticationService;

	private CommunityExploreService communityExploreService;

	@BeforeEach
	void setUp() {
		communityExploreService = new CommunityExploreService(communityRepository, ctagCommunityRepository,
				authenticationService);
		when(authenticationService.findCurrentUser(any())).thenReturn(user(USER_ID));
	}

	private static CommunityDTO dto(int id, String name, long memberCount, boolean isMember) {
		return new CommunityDTO(id, name, null, null, "about " + name, true, memberCount, isMember, false,
				Instant.parse("2026-01-01T00:00:00Z"), false, 3);
	}

	// Tình huống: keeps the order của the được sắp xếp ids và attaches tags. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void keepsTheOrderOfTheSortedIdsAndAttachesTags() {
		when(communityRepository.countExplore(eq(USER_ID), anyString(), anyList(), anyLong())).thenReturn(2L);
		when(communityRepository.findExploreIds(eq(USER_ID), anyString(), anyList(), anyLong(), eq("members"), eq(13), eq(0)))
				.thenReturn(List.of(20, 10));
		// Repository trả không theo thứ tự: service phải dựng lại theo thứ tự id đã sắp xếp.
		when(communityRepository.findViewableByIds(List.of(20, 10), USER_ID))
				.thenReturn(List.of(dto(10, "small", 5, false), dto(20, "big", 500, true)));
		when(ctagCommunityRepository.findTagNamesOf(List.of(20, 10)))
				.thenReturn(List.of(new Object[] { 20, "graphs" }, new Object[] { 20, "java" }, new Object[] { 10, "java" }));

		ExploreCommunityPage result = communityExploreService.explore(firebaseUser(), null, null, "members", 0, 12);

		assertThat(result.items()).extracting(ExploreCommunityDTO::name).containsExactly("big", "small");
		assertThat(result.items().get(0).tags()).containsExactly("graphs", "java");
		assertThat(result.items().get(0).isMember()).isTrue();
		assertThat(result.total()).isEqualTo(2);
		assertThat(result.hasMore()).isFalse();
	}

	// Tình huống: reports có nhiều hơn và drops the extra bản ghi. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void reportsHasMoreAndDropsTheExtraRow() {
		when(communityRepository.countExplore(any(), anyString(), anyList(), anyLong())).thenReturn(30L);
		List<Integer> thirteenIds = IntStream.rangeClosed(1, 13).boxed().toList();
		when(communityRepository.findExploreIds(any(), anyString(), anyList(), anyLong(), anyString(), eq(13), eq(24)))
				.thenReturn(thirteenIds);
		List<Integer> pageIds = thirteenIds.subList(0, 12);
		when(communityRepository.findViewableByIds(pageIds, USER_ID))
				.thenReturn(pageIds.stream().map(id -> dto(id, "c" + id, id, false)).toList());

		ExploreCommunityPage result = communityExploreService.explore(firebaseUser(), null, null, "members", 2, 12);

		assertThat(result.items()).hasSize(12);
		assertThat(result.hasMore()).isTrue();
		assertThat(result.page()).isEqualTo(2);
	}

	// Tình huống: escape like ký tự đại diện và requires every tag. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void escapesLikeWildcardsAndRequiresEveryTag() {
		when(communityRepository.countExplore(any(), anyString(), anyList(), anyLong())).thenReturn(0L);
		when(communityRepository.findExploreIds(any(), anyString(), anyList(), anyLong(), anyString(), anyInt(), anyInt()))
				.thenReturn(List.of());

		ExploreCommunityPage result = communityExploreService.explore(firebaseUser(), "  50%_Off ",
				List.of(" Java ", "java", "graphs", ""), "newest", 0, 12);

		assertThat(result.items()).isEmpty();
		ArgumentCaptor<String> pattern = ArgumentCaptor.forClass(String.class);
		ArgumentCaptor<List<String>> tagNames = ArgumentCaptor.forClass(List.class);
		ArgumentCaptor<Long> tagCount = ArgumentCaptor.forClass(Long.class);
		verify(communityRepository).findExploreIds(eq(USER_ID), pattern.capture(), tagNames.capture(), tagCount.capture(),
				eq("newest"), eq(13), eq(0));
		assertThat(pattern.getValue()).isEqualTo("%50\\%\\_off%");
		assertThat(tagNames.getValue()).containsExactly("java", "graphs");
		assertThat(tagCount.getValue()).isEqualTo(2);
		verify(communityRepository, never()).findViewableByIds(any(), any());
	}

	// Tình huống: dùng aplaceholder tag khi không tag bộ lọc là given. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void usesAPlaceholderTagWhenNoTagFilterIsGiven() {
		when(communityRepository.countExplore(any(), anyString(), anyList(), anyLong())).thenReturn(0L);
		when(communityRepository.findExploreIds(any(), anyString(), anyList(), anyLong(), anyString(), anyInt(), anyInt()))
				.thenReturn(List.of());

		communityExploreService.explore(firebaseUser(), "", List.of(), "name", 0, 12);

		verify(communityRepository).findExploreIds(eq(USER_ID), eq("%%"), eq(List.of("")), eq(0L), eq("name"), eq(13), eq(0));
	}

	// Tình huống: từ chối bad sắp xếp trang kích thước và too many tags. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void rejectsBadSortPageSizeAndTooManyTags() {
		assertErrorCode(() -> communityExploreService.explore(firebaseUser(), null, null, "random", 0, 12),
				ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> communityExploreService.explore(firebaseUser(), null, null, "members", -1, 12),
				ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> communityExploreService.explore(firebaseUser(), null, null, "members", 0, 51),
				ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> communityExploreService.explore(firebaseUser(), null, null, "members", 0, 0),
				ErrorCode.INVALID_REQUEST);
		List<String> elevenTags = IntStream.rangeClosed(1, 11).mapToObj(index -> "tag" + index).toList();
		assertErrorCode(() -> communityExploreService.explore(firebaseUser(), null, elevenTags, "members", 0, 12),
				ErrorCode.INVALID_REQUEST);
	}
}
