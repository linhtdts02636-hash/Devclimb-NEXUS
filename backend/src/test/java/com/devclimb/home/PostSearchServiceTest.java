package com.devclimb.home;

import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.community.CommunityDTO;
import com.devclimb.community.CommunityRepository;
import com.devclimb.post.PostDTO;
import com.devclimb.post.PostRepository;
import com.devclimb.posttag.PostTagService;
import com.devclimb.reaction.ReactionService;
import com.devclimb.upload.AttachmentRepository;

@ExtendWith(MockitoExtension.class)
@Tag("unit")
class PostSearchServiceTest {

	private static final int VIEWER_ID = 7;
	// Ô nhóm tag không dùng: repository nhận danh sách chỉ có chuỗi rỗng.
	private static final List<String> UNUSED = List.of("");

	@Mock
	private PostRepository postRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private ReactionService reactionService;
	@Mock
	private AttachmentRepository attachmentRepository;
	@Mock
	private PostTagService postTagService;

	private PostSearchService postSearchService;

	@BeforeEach
	void setUp() {
		postSearchService = new PostSearchService(postRepository, communityRepository, authenticationService,
				reactionService, attachmentRepository, postTagService);
		lenient().when(authenticationService.findCurrentUser(any())).thenReturn(user(VIEWER_ID));
		lenient().when(reactionService.summariesFor(any(Collection.class), any())).thenReturn(Map.of());
		lenient().when(attachmentRepository.findByPostIdInOrderByIdAsc(any())).thenReturn(List.of());
		lenient().when(postTagService.tagsByPostIds(anyList())).thenReturn(Map.of(30, List.of("java")));
		lenient().when(postRepository.countCommentsByRootPostIds(anyList()))
				.thenReturn(List.<Object[]>of(new Object[] { 30, 4L }));
	}

	private PostDTO postOf(int id, int communityId) {
		return new PostDTO(id, communityId, 1, "Author", null, "Title " + id, "Body " + id, Instant.EPOCH, null, false);
	}

	private CommunityDTO communityOf(int id, String name) {
		return new CommunityDTO(id, name, "image.png", null, null, true, 1L, true, false, Instant.EPOCH, false, 3);
	}

	@Test
	void search_withoutTextAndTags_returnsEmptyWithoutQuerying() {
		PostSearchResponse response = postSearchService.search(firebaseUser(), "   ", List.of(" ", "#"), null, null);

		assertThat(response.posts()).isEmpty();
		assertThat(response.nextCursor()).isNull();
		verifyNoInteractions(postRepository);
	}

	@Test
	void search_escapesLikeWildcardsAndLowercasesText() {
		when(postRepository.searchCommunityPostIds(anyInt(), anyString(), anyList(), anyList(), anyList(), anyList(), anyList(), anyInt(), anyInt()))
				.thenReturn(List.of());

		postSearchService.search(firebaseUser(), "  100%_Done\\ ", null, null, null);

		verify(postRepository).searchCommunityPostIds(eq(VIEWER_ID), eq("%100\\%\\_done\\\\%"), eq(UNUSED), eq(UNUSED),
				eq(UNUSED), eq(UNUSED), eq(UNUSED), eq(Integer.MAX_VALUE), anyInt());
	}

	@Test
	void search_normalizesTagsIntoOneGroupPerValueAndDropsEmptyOnes() {
		stubEmptySearch();

		postSearchService.search(firebaseUser(), null, List.of("#Java", "java", "  DP ", "", "#"), null, null);

		verify(postRepository).searchCommunityPostIds(eq(VIEWER_ID), eq("%"), eq(List.of("java")), eq(List.of("java")),
				eq(List.of("dp")), eq(UNUSED), eq(UNUSED), eq(Integer.MAX_VALUE), anyInt());
	}

	@Test
	void search_splitsAlternativesOfOneValueIntoAnOrGroup() {
		stubEmptySearch();

		postSearchService.search(firebaseUser(), null, List.of("Java || #Python ||java", "array"), null, null);

		verify(postRepository).searchCommunityPostIds(eq(VIEWER_ID), eq("%"), eq(List.of("java", "python")),
				eq(List.of("array")), eq(UNUSED), eq(UNUSED), eq(UNUSED), eq(Integer.MAX_VALUE), anyInt());
	}

	@Test
	void search_ignoresEmptyAlternativesAndGroupsThatAreEmpty() {
		stubEmptySearch();

		postSearchService.search(firebaseUser(), null, List.of("||", "a||||b||", "#||  ", "c"), null, null);

		verify(postRepository).searchCommunityPostIds(eq(VIEWER_ID), eq("%"), eq(List.of("a", "b")),
				eq(List.of("c")), eq(UNUSED), eq(UNUSED), eq(UNUSED), eq(Integer.MAX_VALUE), anyInt());
	}

	@Test
	void search_keepsOnlyTheFirstFiveGroups() {
		stubEmptySearch();

		postSearchService.search(firebaseUser(), null, List.of("a", "b", "c", "d", "e", "f", "g"), null, null);

		verify(postRepository).searchCommunityPostIds(eq(VIEWER_ID), eq("%"), eq(List.of("a")), eq(List.of("b")),
				eq(List.of("c")), eq(List.of("d")), eq(List.of("e")), eq(Integer.MAX_VALUE), anyInt());
	}

	@Test
	void search_keepsOnlyTheFirstFiveAlternativesOfAGroup() {
		stubEmptySearch();

		postSearchService.search(firebaseUser(), null, List.of("a||b||c||d||e||f||g"), null, null);

		verify(postRepository).searchCommunityPostIds(eq(VIEWER_ID), eq("%"), eq(List.of("a", "b", "c", "d", "e")),
				eq(UNUSED), eq(UNUSED), eq(UNUSED), eq(UNUSED), eq(Integer.MAX_VALUE), anyInt());
	}

	@Test
	void search_combinesTextWithOrGroup() {
		stubEmptySearch();

		postSearchService.search(firebaseUser(), "Seed", List.of("java||python"), null, null);

		verify(postRepository).searchCommunityPostIds(eq(VIEWER_ID), eq("%seed%"), eq(List.of("java", "python")),
				eq(UNUSED), eq(UNUSED), eq(UNUSED), eq(UNUSED), eq(Integer.MAX_VALUE), anyInt());
	}

	@Test
	void search_truncatesVeryLongText() {
		stubEmptySearch();

		postSearchService.search(firebaseUser(), "a".repeat(500), null, null, null);

		ArgumentCaptor<String> pattern = ArgumentCaptor.forClass(String.class);
		verify(postRepository).searchCommunityPostIds(anyInt(), pattern.capture(), anyList(), anyList(), anyList(),
				anyList(), anyList(), anyInt(), anyInt());
		assertThat(pattern.getValue()).hasSize(PostSearchService.MAXIMUM_TEXT_LENGTH + 2);
	}

	private void stubEmptySearch() {
		when(postRepository.searchCommunityPostIds(anyInt(), anyString(), anyList(), anyList(), anyList(), anyList(),
				anyList(), anyInt(), anyInt())).thenReturn(List.of());
	}

	@Test
	void clampLimit_usesDefaultAndMaximum() {
		assertThat(PostSearchService.clampLimit(null)).isEqualTo(PostSearchService.DEFAULT_LIMIT);
		assertThat(PostSearchService.clampLimit(0)).isEqualTo(PostSearchService.DEFAULT_LIMIT);
		assertThat(PostSearchService.clampLimit(-5)).isEqualTo(PostSearchService.DEFAULT_LIMIT);
		assertThat(PostSearchService.clampLimit(10)).isEqualTo(10);
		assertThat(PostSearchService.clampLimit(9999)).isEqualTo(PostSearchService.MAXIMUM_LIMIT);
	}

	@Test
	void search_fetchesOneExtraRowToBuildTheNextCursor() {
		List<Integer> ids = new ArrayList<>(List.of(30, 20, 10));
		when(postRepository.searchCommunityPostIds(anyInt(), anyString(), anyList(), anyList(), anyList(), anyList(), anyList(), anyInt(), eq(3)))
				.thenReturn(ids);
		when(postRepository.findFeedPostsByIds(anyList())).thenReturn(List.of(postOf(30, 1), postOf(20, 1)));
		when(communityRepository.findViewableByIds(anyList(), eq(VIEWER_ID))).thenReturn(List.of(communityOf(1, "java")));

		PostSearchResponse response = postSearchService.search(firebaseUser(), "title", null, null, 2);

		assertThat(response.posts()).extracting(item -> item.post().id()).containsExactly(30, 20);
		assertThat(response.nextCursor()).isEqualTo(20);
	}

	@Test
	void search_lastPageHasNoCursor() {
		when(postRepository.searchCommunityPostIds(anyInt(), anyString(), anyList(), anyList(), anyList(), anyList(), anyList(), anyInt(), anyInt()))
				.thenReturn(List.of(30));
		when(postRepository.findFeedPostsByIds(anyList())).thenReturn(List.of(postOf(30, 1)));
		when(communityRepository.findViewableByIds(anyList(), eq(VIEWER_ID))).thenReturn(List.of(communityOf(1, "java")));

		PostSearchResponse response = postSearchService.search(firebaseUser(), "title", null, 99, null);

		assertThat(response.nextCursor()).isNull();
		HomePostItemDTO item = response.posts().get(0);
		assertThat(item.communityName()).isEqualTo("java");
		assertThat(item.tags()).containsExactly("java");
		assertThat(item.post().commentCount()).isEqualTo(4L);
	}

	@Test
	void search_dropsPostsWhoseCommunityTheViewerCannotSee() {
		when(postRepository.searchCommunityPostIds(anyInt(), anyString(), anyList(), anyList(), anyList(), anyList(), anyList(), anyInt(), anyInt()))
				.thenReturn(List.of(30, 20));
		when(postRepository.findFeedPostsByIds(anyList())).thenReturn(List.of(postOf(30, 1), postOf(20, 2)));
		// Cộng đồng 2 riêng tư và người xem không tham gia nên findViewableByIds không trả về nó.
		when(communityRepository.findViewableByIds(anyList(), eq(VIEWER_ID))).thenReturn(List.of(communityOf(1, "java")));

		PostSearchResponse response = postSearchService.search(firebaseUser(), "title", null, null, null);

		assertThat(response.posts()).extracting(item -> item.post().id()).containsExactly(30);
	}

	@Test
	void search_passesViewerIdToTheVisibilityQuery() {
		when(postRepository.searchCommunityPostIds(anyInt(), anyString(), anyList(), anyList(), anyList(), anyList(), anyList(), anyInt(), anyInt()))
				.thenReturn(List.of());

		postSearchService.search(firebaseUser(), "x", null, null, null);

		verify(postRepository).searchCommunityPostIds(eq(VIEWER_ID), anyString(), anyList(), anyList(), anyList(),
				anyList(), anyList(), anyInt(), anyInt());
		verify(postRepository, never()).findFeedPostsByIds(any());
	}
}
