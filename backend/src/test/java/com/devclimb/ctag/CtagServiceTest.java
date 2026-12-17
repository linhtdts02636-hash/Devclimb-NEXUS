package com.devclimb.ctag;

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

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.user.User;

@Tag("unit")
// Test nghiệp vụ tag community: chuẩn hóa, tối đa 5 tag, tối đa 50 ký tự,
// cộng đồng công khai/rộng tư, quyền owner và thay thế danh sách tag.
@ExtendWith(MockitoExtension.class)
class CtagServiceTest {

	private static final int USER_ID = 5;
	private static final int COMMUNITY_ID = 10;
	private static final String COMMUNITY_NAME = "algorithms";

	@Mock
	private CtagRepository ctagRepository;
	@Mock
	private CtagCommunityRepository ctagCommunityRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private AuthenticationService authenticationService;

	@InjectMocks
	private CtagService ctagService;

	// Hai dòng aggregate (ctag_id, ctag_name, community_count) đúng kiểu
	// Object[] mà query native trả về.
	private static List<Object[]> usageRows() {
		return List.<Object[]>of(
				new Object[] { 1, "java", 4L },
				new Object[] { 2, "spring-boot", 2L });
	}

	private void givenCurrentUser() {
		when(authenticationService.findCurrentUser(any())).thenReturn(user(USER_ID));
	}

	private void givenCommunity(String name, Community target) {
		when(communityRepository.findByNameAndActiveTrue(name)).thenReturn(Optional.of(target));
	}

	private void givenMembership(UserCommunity member) {
		when(userCommunityRepository.findById(member.getId())).thenReturn(Optional.of(member));
	}

	// ---------- listTags ----------

	@Test
	void listTags_normalizesSearchAndMapsAggregateRows() {
		when(ctagRepository.findTagUsage("%java%")).thenReturn(usageRows());

		List<CtagDTO> result = ctagService.listTags("  Java  ");

		assertThat(result).extracting(CtagDTO::id).containsExactly(1, 2);
		assertThat(result).extracting(CtagDTO::name).containsExactly("java", "spring-boot");
		assertThat(result).extracting(CtagDTO::communityCount).containsExactly(4L, 2L);
	}

	@Test
	void listTags_nullSearchQueriesEveryTag() {
		when(ctagRepository.findTagUsage("%%")).thenReturn(List.of());

		assertThat(ctagService.listTags(null)).isEmpty();
		verify(ctagRepository).findTagUsage("%%");
	}

	@Test
	void listTags_collapsesWhitespaceAndHyphensInSearch() {
		when(ctagRepository.findTagUsage("%spring-boot%")).thenReturn(List.of());

		ctagService.listTags("  Spring   Boot  ");

		verify(ctagRepository).findTagUsage("%spring-boot%");
	}

	@Test
	void listTags_blankSearchUsesWildcardOnly() {
		when(ctagRepository.findTagUsage("%%")).thenReturn(List.of());

		ctagService.listTags("   ");

		verify(ctagRepository).findTagUsage("%%");
	}

	// ---------- listCommunityTags ----------

	@Test
	void listCommunityTags_publicCommunityReturnsTags() {
		givenCurrentUser();
		Community publicCommunity = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		givenCommunity(COMMUNITY_NAME, publicCommunity);
		when(ctagCommunityRepository.findUsageOfCommunity(COMMUNITY_ID)).thenReturn(usageRows());

		List<CtagDTO> result = ctagService.listCommunityTags(firebaseUser(), COMMUNITY_NAME);

		assertThat(result).extracting(CtagDTO::name).containsExactly("java", "spring-boot");
		// Cộng đồng công khai không cần tra membership.
		verify(userCommunityRepository, never()).findById(any());
	}

	@Test
	void listCommunityTags_missingCommunityThrowsNotFound() {
		givenCurrentUser();
		when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME)).thenReturn(Optional.empty());

		assertErrorCode(() -> ctagService.listCommunityTags(firebaseUser(), COMMUNITY_NAME),
				ErrorCode.COMMUNITY_NOT_FOUND);
	}

	@Test
	void listCommunityTags_privateCommunityWithoutMembershipThrowsNotFound() {
		givenCurrentUser();
		Community privateCommunity = community(COMMUNITY_ID, COMMUNITY_NAME, false, 3);
		givenCommunity(COMMUNITY_NAME, privateCommunity);
		when(userCommunityRepository.findById(new UserCommunityId(USER_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		assertErrorCode(() -> ctagService.listCommunityTags(firebaseUser(), COMMUNITY_NAME),
				ErrorCode.COMMUNITY_NOT_FOUND);
	}

	@Test
	void listCommunityTags_privateCommunityMemberSeesTags() {
		givenCurrentUser();
		Community privateCommunity = community(COMMUNITY_ID, COMMUNITY_NAME, false, 3);
		givenCommunity(COMMUNITY_NAME, privateCommunity);
		givenMembership(membership(USER_ID, COMMUNITY_ID, false));
		when(ctagCommunityRepository.findUsageOfCommunity(COMMUNITY_ID)).thenReturn(usageRows());

		List<CtagDTO> result = ctagService.listCommunityTags(firebaseUser(), COMMUNITY_NAME);

		assertThat(result).extracting(CtagDTO::name).containsExactly("java", "spring-boot");
	}

	// ---------- updateCommunityTags ----------

	@Test
	void updateCommunityTags_nonOwnerIsForbiddenAndTagsStayUntouched() {
		givenCurrentUser();
		Community publicCommunity = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		givenCommunity(COMMUNITY_NAME, publicCommunity);
		givenMembership(membership(USER_ID, COMMUNITY_ID, false));

		assertErrorCode(
				() -> ctagService.updateCommunityTags(firebaseUser(), COMMUNITY_NAME,
						new UpdateCommunityTagsRequest(List.of("java"))),
				ErrorCode.COMMUNITY_FORBIDDEN);

		verify(ctagCommunityRepository, never()).deleteByIdCommunityId(any());
		verify(ctagRepository, never()).insertIfAbsent(any());
	}

	@Test
	void updateCommunityTags_userWithoutMembershipIsForbidden() {
		givenCurrentUser();
		Community publicCommunity = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		givenCommunity(COMMUNITY_NAME, publicCommunity);
		when(userCommunityRepository.findById(new UserCommunityId(USER_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		assertErrorCode(
				() -> ctagService.updateCommunityTags(firebaseUser(), COMMUNITY_NAME,
						new UpdateCommunityTagsRequest(List.of("java"))),
				ErrorCode.COMMUNITY_FORBIDDEN);

		verify(ctagCommunityRepository, never()).deleteByIdCommunityId(any());
	}

	@Test
	void updateCommunityTags_ownerNormalizesDeduplicatesAndReplaces() {
		givenCurrentUser();
		Community publicCommunity = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		givenCommunity(COMMUNITY_NAME, publicCommunity);
		givenMembership(membership(USER_ID, COMMUNITY_ID, true));
		when(ctagRepository.findByNameIn(List.of("java", "spring-boot", "a-b")))
				.thenReturn(List.of(new Ctag("java"), new Ctag("spring-boot"), new Ctag("a-b")));
		when(ctagCommunityRepository.findUsageOfCommunity(COMMUNITY_ID)).thenReturn(usageRows());

		List<CtagDTO> result = ctagService.updateCommunityTags(firebaseUser(), COMMUNITY_NAME,
				new UpdateCommunityTagsRequest(
						Arrays.asList(" Java ", "java", "Spring Boot", "", null, "  --a--b--  ")));

		// Thay tag phải xoá liên kết cũ trước rồi mới upsert/ghi liên kết mới.
		InOrder order = inOrder(ctagCommunityRepository, ctagRepository);
		order.verify(ctagCommunityRepository).deleteByIdCommunityId(COMMUNITY_ID);
		order.verify(ctagRepository).insertIfAbsent("java");
		order.verify(ctagRepository).insertIfAbsent("spring-boot");
		order.verify(ctagRepository).insertIfAbsent("a-b");

		@SuppressWarnings("unchecked")
		ArgumentCaptor<List<CtagCommunity>> links = ArgumentCaptor.forClass(List.class);
		verify(ctagCommunityRepository).saveAll(links.capture());
		assertThat(links.getValue())
				.extracting(link -> link.getCtag().getName())
				.containsExactly("java", "spring-boot", "a-b");
		verify(ctagCommunityRepository).flush();

		assertThat(result).extracting(CtagDTO::name).containsExactly("java", "spring-boot");
	}

	@Test
	void updateCommunityTags_nullListClearsEveryTag() {
		givenCurrentUser();
		Community publicCommunity = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		givenCommunity(COMMUNITY_NAME, publicCommunity);
		givenMembership(membership(USER_ID, COMMUNITY_ID, true));
		when(ctagCommunityRepository.findUsageOfCommunity(COMMUNITY_ID)).thenReturn(List.of());

		List<CtagDTO> result = ctagService.updateCommunityTags(firebaseUser(), COMMUNITY_NAME,
				new UpdateCommunityTagsRequest(null));

		verify(ctagCommunityRepository).deleteByIdCommunityId(COMMUNITY_ID);
		verify(ctagRepository, never()).insertIfAbsent(any());
		verify(ctagCommunityRepository, never()).saveAll(any());
		verify(ctagCommunityRepository).flush();
		assertThat(result).isEmpty();
	}

	@Test
	void updateCommunityTags_onlyBlankTagsClearsEveryTag() {
		givenCurrentUser();
		Community publicCommunity = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		givenCommunity(COMMUNITY_NAME, publicCommunity);
		givenMembership(membership(USER_ID, COMMUNITY_ID, true));
		when(ctagCommunityRepository.findUsageOfCommunity(COMMUNITY_ID)).thenReturn(List.of());

		ctagService.updateCommunityTags(firebaseUser(), COMMUNITY_NAME,
				new UpdateCommunityTagsRequest(Arrays.asList("", "   ", null)));

		verify(ctagRepository, never()).insertIfAbsent(any());
		verify(ctagCommunityRepository, never()).saveAll(any());
	}

	// ---------- replaceTags: validate trước khi xoá dữ liệu ----------

	private Community ownerCommunitySetup() {
		givenCurrentUser();
		Community publicCommunity = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		givenCommunity(COMMUNITY_NAME, publicCommunity);
		givenMembership(membership(USER_ID, COMMUNITY_ID, true));
		return publicCommunity;
	}

	@Test
	void replaceTags_rejectsMoreThanFiveDistinctTagsBeforeDeleting() {
		ownerCommunitySetup();

		assertErrorCode(
				() -> ctagService.updateCommunityTags(firebaseUser(), COMMUNITY_NAME,
						new UpdateCommunityTagsRequest(List.of("a", "b", "c", "d", "e", "f"))),
				ErrorCode.INVALID_REQUEST);

		// Validation chạy trước deleteByIdCommunityId nên dữ liệu cũ còn nguyên.
		verify(ctagCommunityRepository, never()).deleteByIdCommunityId(any());
	}

	@Test
	void replaceTags_countsDuplicatesOnceForTheFiveTagLimit() {
		ownerCommunitySetup();
		when(ctagRepository.findByNameIn(List.of("a", "b", "c", "d", "e")))
				.thenReturn(List.of(new Ctag("a"), new Ctag("b"), new Ctag("c"), new Ctag("d"), new Ctag("e")));
		when(ctagCommunityRepository.findUsageOfCommunity(COMMUNITY_ID)).thenReturn(List.of());

		ctagService.updateCommunityTags(firebaseUser(), COMMUNITY_NAME,
				new UpdateCommunityTagsRequest(List.of("a", "a", "B", "b", "c", "d", "e")));

		verify(ctagCommunityRepository).deleteByIdCommunityId(COMMUNITY_ID);
		verify(ctagRepository).insertIfAbsent("a");
		verify(ctagRepository).insertIfAbsent("e");
	}

	@Test
	void replaceTags_rejectsTagLongerThanFiftyCharactersBeforeDeleting() {
		ownerCommunitySetup();

		assertErrorCode(
				() -> ctagService.updateCommunityTags(firebaseUser(), COMMUNITY_NAME,
						new UpdateCommunityTagsRequest(List.of("x".repeat(51)))),
				ErrorCode.INVALID_REQUEST);

		verify(ctagCommunityRepository, never()).deleteByIdCommunityId(any());
	}

	@Test
	void replaceTags_acceptsTagOfExactlyFiftyCharacters() {
		ownerCommunitySetup();
		String maxTag = "x".repeat(50);
		when(ctagRepository.findByNameIn(List.of(maxTag))).thenReturn(List.of(new Ctag(maxTag)));
		when(ctagCommunityRepository.findUsageOfCommunity(COMMUNITY_ID)).thenReturn(List.of());

		ctagService.updateCommunityTags(firebaseUser(), COMMUNITY_NAME,
				new UpdateCommunityTagsRequest(List.of(maxTag)));

		verify(ctagRepository).insertIfAbsent(maxTag);
		verify(ctagCommunityRepository).saveAll(any());
	}
}
