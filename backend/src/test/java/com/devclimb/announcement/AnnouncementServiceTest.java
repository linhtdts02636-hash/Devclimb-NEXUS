package com.devclimb.announcement;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.user.User;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;

@ExtendWith(MockitoExtension.class)
class AnnouncementServiceTest {

	private static final Integer ANNOUNCEMENT_ID = 9;

	@Mock
	private AnnouncementRepository announcementRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private EntityManager entityManager;
	@Mock
	private Query query;

	private AnnouncementService service;
	private AuthenticatedFirebaseUser firebaseUser;
	private User admin;

	@BeforeEach
	void setUp() {
		service = new AnnouncementService(announcementRepository, authenticationService, entityManager);
		firebaseUser = firebaseUser();
		admin = user(6);
		ReflectionTestUtils.setField(admin, "admin", true);
	}

	private Announcement announcement(Integer id, Instant createdAt, Instant updatedAt, boolean pinned,
			AnnouncementType type, String title, String content) {
		Announcement announcement = new Announcement(admin, title, content, type);
		ReflectionTestUtils.setField(announcement, "id", id);
		ReflectionTestUtils.setField(announcement, "createdAt", createdAt);
		ReflectionTestUtils.setField(announcement, "updatedAt", updatedAt);
		ReflectionTestUtils.setField(announcement, "pinned", pinned);
		return announcement;
	}

	private void stubAdmin() {
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(admin);
	}

	private void stubPinLock() {
		when(entityManager.createNativeQuery(anyString())).thenReturn(query);
		when(query.setParameter(anyString(), any())).thenReturn(query);
	}

	@Test
	void create_byAdminTrimsFieldsAndReturnsSavedAnnouncement() {
		stubAdmin();
		when(announcementRepository.save(any(Announcement.class))).thenAnswer(invocation -> {
			Announcement saved = invocation.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 7);
			ReflectionTestUtils.setField(saved, "createdAt", Instant.now());
			return saved;
		});

		AnnouncementDTO result = service.create(firebaseUser,
				new CreateAnnouncementRequest("  Launch night  ", "  Details here  ", AnnouncementType.RELEASE));

		assertThat(result.id()).isEqualTo(7);
		assertThat(result.title()).isEqualTo("Launch night");
		assertThat(result.content()).isEqualTo("Details here");
		assertThat(result.type()).isEqualTo(AnnouncementType.RELEASE);
		assertThat(result.author().userId()).isEqualTo(6);
		assertThat(result.pinned()).isFalse();
		assertThat(result.published()).isTrue();
		assertThat(result.updatedAt()).isNull();
	}

	@Test
	void create_canSaveUnpublishedDraft() {
		stubAdmin();
		when(announcementRepository.save(any(Announcement.class))).thenAnswer(invocation -> {
			Announcement saved = invocation.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 8);
			ReflectionTestUtils.setField(saved, "createdAt", Instant.now());
			return saved;
		});

		AnnouncementDTO result = service.create(firebaseUser,
				new CreateAnnouncementRequest("Draft", "Hidden", AnnouncementType.GENERAL, false));

		assertThat(result.published()).isFalse();
	}

	@Test
	void create_defaultsToPublishedWhenFlagIsMissing() {
		stubAdmin();
		when(announcementRepository.save(any(Announcement.class))).thenAnswer(invocation -> {
			Announcement saved = invocation.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 8);
			ReflectionTestUtils.setField(saved, "createdAt", Instant.now());
			return saved;
		});

		AnnouncementDTO result = service.create(firebaseUser,
				new CreateAnnouncementRequest("Title", "Content", AnnouncementType.GENERAL, null));

		assertThat(result.published()).isTrue();
	}

	@Test
	void create_nonAdminIsRejectedWithoutTouchingRepository() {
		User normalUser = user(3);
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(normalUser);

		assertErrorCode(() -> service.create(firebaseUser,
				new CreateAnnouncementRequest("Title", "Content", AnnouncementType.GENERAL)),
				ErrorCode.PLATFORM_ADMIN_REQUIRED);

		verifyNoInteractions(announcementRepository);
	}

	@Test
	void create_rejectsBlankTitle() {
		stubAdmin();

		assertErrorCode(() -> service.create(firebaseUser,
				new CreateAnnouncementRequest("   ", "Content", AnnouncementType.GENERAL)),
				ErrorCode.ANNOUNCEMENT_TITLE_INVALID);
	}

	@Test
	void create_rejectsTitleLongerThan255Characters() {
		stubAdmin();

		assertErrorCode(() -> service.create(firebaseUser,
				new CreateAnnouncementRequest("x".repeat(256), "Content", AnnouncementType.GENERAL)),
				ErrorCode.ANNOUNCEMENT_TITLE_INVALID);
	}

	@Test
	void create_rejectsHtmlWithoutVisibleText() {
		stubAdmin();

		assertErrorCode(() -> service.create(firebaseUser,
				new CreateAnnouncementRequest("Title", "<p></p>", AnnouncementType.GENERAL)),
				ErrorCode.ANNOUNCEMENT_CONTENT_INVALID);
	}

	@Test
	void create_rejectsContentOverTenThousandCharacters() {
		stubAdmin();

		assertErrorCode(() -> service.create(firebaseUser,
				new CreateAnnouncementRequest("Title", "x".repeat(10_001), AnnouncementType.GENERAL)),
				ErrorCode.ANNOUNCEMENT_CONTENT_TOO_LONG);
	}

	@Test
	void create_rejectsBlankContent() {
		stubAdmin();

		assertErrorCode(() -> service.create(firebaseUser,
				new CreateAnnouncementRequest("Title", " \n ", AnnouncementType.GENERAL)),
				ErrorCode.ANNOUNCEMENT_CONTENT_INVALID);
	}

	@Test
	void create_rejectsMissingType() {
		stubAdmin();

		assertErrorCode(() -> service.create(firebaseUser,
				new CreateAnnouncementRequest("Title", "Content", null)),
				ErrorCode.ANNOUNCEMENT_TYPE_INVALID);
	}

	@Test
	void update_changesContentAndResetsRibbonWindowWithoutTouchingAuthorOrCreatedAt() {
		stubAdmin();
		Instant createdAt = Instant.now().minus(20, ChronoUnit.DAYS);
		Announcement existing = announcement(ANNOUNCEMENT_ID, createdAt, null, false,
				AnnouncementType.GENERAL, "Old title", "Old content");
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(existing));
		when(announcementRepository.save(existing)).thenReturn(existing);

		AnnouncementDTO result = service.update(firebaseUser, ANNOUNCEMENT_ID,
				new UpdateAnnouncementRequest("New title", "New content", AnnouncementType.SECURITY));

		assertThat(result.title()).isEqualTo("New title");
		assertThat(result.content()).isEqualTo("New content");
		assertThat(result.type()).isEqualTo(AnnouncementType.SECURITY);
		assertThat(result.createdAt()).isEqualTo(createdAt);
		assertThat(result.author().userId()).isEqualTo(admin.getId());
		assertThat(result.updatedAt()).isAfter(createdAt);
		assertThat(result.published()).isTrue();
	}

	@Test
	void update_withoutActualChangesKeepsUpdatedAt() {
		stubAdmin();
		Instant updatedAt = Instant.now().minus(2, ChronoUnit.DAYS);
		Announcement existing = announcement(ANNOUNCEMENT_ID, Instant.now().minus(10, ChronoUnit.DAYS),
				updatedAt, false, AnnouncementType.GENERAL, "Title", "Content");
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(existing));

		AnnouncementDTO result = service.update(firebaseUser, ANNOUNCEMENT_ID,
				new UpdateAnnouncementRequest("Title", "Content", AnnouncementType.GENERAL));

		assertThat(result.updatedAt()).isEqualTo(updatedAt);
		verify(announcementRepository, never()).save(any(Announcement.class));
	}

	@Test
	void update_publishingDraftRefreshesRibbonWindow() {
		stubAdmin();
		Instant createdAt = Instant.now().minus(30, ChronoUnit.DAYS);
		Announcement draft = announcement(ANNOUNCEMENT_ID, createdAt, null, false,
				AnnouncementType.GENERAL, "Draft", "Hidden");
		ReflectionTestUtils.setField(draft, "published", false);
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(draft));
		when(announcementRepository.save(draft)).thenReturn(draft);

		AnnouncementDTO result = service.update(firebaseUser, ANNOUNCEMENT_ID,
				new UpdateAnnouncementRequest("Draft", "Hidden", AnnouncementType.GENERAL, true));

		assertThat(result.published()).isTrue();
		assertThat(result.updatedAt()).isAfter(createdAt);
		verify(announcementRepository).save(draft);
	}

	@Test
	void update_canUnpublishAnnouncement() {
		stubAdmin();
		Announcement published = announcement(ANNOUNCEMENT_ID, Instant.now().minus(1, ChronoUnit.DAYS),
				null, false, AnnouncementType.GENERAL, "Title", "Content");
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(published));
		when(announcementRepository.save(published)).thenReturn(published);

		AnnouncementDTO result = service.update(firebaseUser, ANNOUNCEMENT_ID,
				new UpdateAnnouncementRequest("Title", "Content", AnnouncementType.GENERAL, false));

		assertThat(result.published()).isFalse();
		verify(announcementRepository).save(published);
	}

	@Test
	void update_missingAnnouncementReturnsNotFound() {
		stubAdmin();
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.empty());

		assertErrorCode(() -> service.update(firebaseUser, ANNOUNCEMENT_ID,
				new UpdateAnnouncementRequest("Title", "Content", AnnouncementType.GENERAL)),
				ErrorCode.ANNOUNCEMENT_NOT_FOUND);
	}

	@Test
	void get_missingAnnouncementReturnsNotFound() {
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.empty());

		assertErrorCode(() -> service.get(ANNOUNCEMENT_ID), ErrorCode.ANNOUNCEMENT_NOT_FOUND);
	}

	@Test
	void get_unpublishedAnnouncementIsHiddenFromPublicEndpoint() {
		Announcement draft = announcement(ANNOUNCEMENT_ID, Instant.now(), null, false,
				AnnouncementType.GENERAL, "Draft", "Hidden");
		ReflectionTestUtils.setField(draft, "published", false);
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(draft));

		assertErrorCode(() -> service.get(ANNOUNCEMENT_ID), ErrorCode.ANNOUNCEMENT_NOT_FOUND);
	}

	@Test
	void getForAdmin_returnsDraftForEditing() {
		stubAdmin();
		Announcement draft = announcement(ANNOUNCEMENT_ID, Instant.now(), null, false,
				AnnouncementType.GENERAL, "Draft", "Hidden");
		ReflectionTestUtils.setField(draft, "published", false);
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(draft));

		AnnouncementDTO result = service.getForAdmin(firebaseUser, ANNOUNCEMENT_ID);

		assertThat(result.published()).isFalse();
		assertThat(result.content()).isEqualTo("Hidden");
	}

	@Test
	void ribbon_usesLatestEditTimeAndSevenDayCutoff() {
		Instant now = Instant.now();
		Announcement recentlyEdited = announcement(2, now.minus(30, ChronoUnit.DAYS),
				now.minus(2, ChronoUnit.DAYS), false, AnnouncementType.FEATURE, "Recent", "Content");
		when(announcementRepository.findRibbon(any(Instant.class))).thenReturn(List.of(recentlyEdited));

		List<AnnouncementRibbonDTO> result = service.ribbon();

		assertThat(result).hasSize(1);
		assertThat(result.getFirst().effectiveAt()).isEqualTo(recentlyEdited.getUpdatedAt());
		ArgumentCaptor<Instant> cutoff = ArgumentCaptor.forClass(Instant.class);
		verify(announcementRepository).findRibbon(cutoff.capture());
		assertThat(cutoff.getValue()).isBetween(now.minus(Duration.ofDays(7)).minusSeconds(5),
				now.minus(Duration.ofDays(7)).plusSeconds(5));
	}

	@Test
	void ribbon_usesCreatedAtWhenNeverEdited() {
		Instant createdAt = Instant.now().minus(1, ChronoUnit.DAYS);
		Announcement neverEdited = announcement(3, createdAt, null, false, AnnouncementType.EVENT, "Event",
				"Content");
		when(announcementRepository.findRibbon(any(Instant.class))).thenReturn(List.of(neverEdited));

		List<AnnouncementRibbonDTO> result = service.ribbon();

		assertThat(result.getFirst().effectiveAt()).isEqualTo(createdAt);
	}

	@Test
	void list_summaryKeepsAngleBracketsInLegacyPlainText() {
		Announcement legacy = announcement(7, Instant.now(), null, false, AnnouncementType.GENERAL, "Legacy",
				"Use a <foo and c> d, x<y and z>w");
		when(announcementRepository.findPage(any(Pageable.class))).thenReturn(List.of(legacy));
		when(announcementRepository.countByPublishedTrue()).thenReturn(1L);
		when(announcementRepository.countByPinnedTrueAndPublishedTrue()).thenReturn(0L);

		AnnouncementPageDTO page = service.list(0, 20);

		assertThat(page.items().getFirst().summary()).isEqualTo("Use a <foo and c> d, x<y and z>w");
	}

	@Test
	void list_summaryStripsHtmlTagsFromRichContent() {
		Announcement rich = announcement(6, Instant.now(), null, false, AnnouncementType.GENERAL, "Rich",
				"<p>Hello <strong>world</strong> &amp; co</p><p>Second</p>");
		when(announcementRepository.findPage(any(Pageable.class))).thenReturn(List.of(rich));
		when(announcementRepository.countByPublishedTrue()).thenReturn(1L);
		when(announcementRepository.countByPinnedTrueAndPublishedTrue()).thenReturn(0L);

		AnnouncementPageDTO page = service.list(0, 20);

		assertThat(page.items().getFirst().summary()).isEqualTo("Hello world & co Second");
	}

	@Test
	void list_returnsPinnedFirstPageWithSummaryAndPaginationFlags() {
		Instant now = Instant.now();
		Announcement pinned = announcement(4, now, null, true, AnnouncementType.MAINTENANCE,
				"Maintenance", "Short content");
		Announcement regular = announcement(5, now.minus(1, ChronoUnit.HOURS), null, false,
				AnnouncementType.GENERAL, "General", "Line one\n\nLine   two " + "x".repeat(300));
		when(announcementRepository.findPage(any(Pageable.class))).thenReturn(List.of(pinned, regular));
		when(announcementRepository.countByPublishedTrue()).thenReturn(25L);
		when(announcementRepository.countByPinnedTrueAndPublishedTrue()).thenReturn(1L);

		AnnouncementPageDTO page = service.list(0, 20);

		assertThat(page.items()).hasSize(2);
		assertThat(page.items().getFirst().pinned()).isTrue();
		assertThat(page.total()).isEqualTo(25);
		assertThat(page.pinnedCount()).isEqualTo(1);
		assertThat(page.hasMore()).isTrue();
		assertThat(page.items().get(1).summary()).startsWith("Line one Line two xxx").endsWith("…");
		// Endpoint công khai chỉ trả bản đã publish.
		verify(announcementRepository).findPage(any(Pageable.class));
	}

	@Test
	void listForAdmin_includesDraftsAndUsesUnfilteredCounts() {
		stubAdmin();
		Instant now = Instant.now();
		Announcement published = announcement(4, now, null, true, AnnouncementType.MAINTENANCE,
				"Maintenance", "Short content");
		Announcement draft = announcement(5, now.minus(1, ChronoUnit.HOURS), null, false,
				AnnouncementType.GENERAL, "Draft", "Hidden content");
		ReflectionTestUtils.setField(draft, "published", false);
		when(announcementRepository.findManagePage(any(Pageable.class))).thenReturn(List.of(published, draft));
		when(announcementRepository.count()).thenReturn(2L);
		when(announcementRepository.countByPinnedTrue()).thenReturn(1L);

		AnnouncementPageDTO page = service.listForAdmin(firebaseUser, 0, 20);

		assertThat(page.items()).hasSize(2);
		assertThat(page.items().get(1).published()).isFalse();
		assertThat(page.total()).isEqualTo(2);
		assertThat(page.pinnedCount()).isEqualTo(1);
		verify(announcementRepository).findManagePage(any(Pageable.class));
	}

	@Test
	void listForAdmin_nonAdminIsRejectedWithoutTouchingRepository() {
		User normalUser = user(3);
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(normalUser);

		assertErrorCode(() -> service.listForAdmin(firebaseUser, 0, 20), ErrorCode.PLATFORM_ADMIN_REQUIRED);

		verifyNoInteractions(announcementRepository);
	}

	@Test
	void list_rejectsInvalidPageOrSize() {
		assertErrorCode(() -> service.list(-1, 20), ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> service.list(0, 0), ErrorCode.INVALID_REQUEST);
		assertErrorCode(() -> service.list(0, 51), ErrorCode.INVALID_REQUEST);
		verifyNoInteractions(announcementRepository);
	}

	@Test
	void pin_addsAnnouncementWhenUnderLimit() {
		stubAdmin();
		stubPinLock();
		Announcement existing = announcement(ANNOUNCEMENT_ID, Instant.now(), null, false,
				AnnouncementType.RELEASE, "Title", "Content");
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(existing));
		when(announcementRepository.countByPinnedTrue()).thenReturn(4L);
		when(announcementRepository.save(existing)).thenReturn(existing);

		AnnouncementDTO result = service.pin(firebaseUser, ANNOUNCEMENT_ID);

		assertThat(result.pinned()).isTrue();
		verify(entityManager).createNativeQuery(anyString());
	}

	@Test
	void pin_isIdempotentWhenAlreadyPinned() {
		stubAdmin();
		stubPinLock();
		Announcement existing = announcement(ANNOUNCEMENT_ID, Instant.now(), null, true,
				AnnouncementType.RELEASE, "Title", "Content");
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(existing));

		AnnouncementDTO result = service.pin(firebaseUser, ANNOUNCEMENT_ID);

		assertThat(result.pinned()).isTrue();
		verify(announcementRepository, never()).countByPinnedTrue();
		verify(announcementRepository, never()).save(any(Announcement.class));
	}

	@Test
	void pin_rejectsSixthPinnedAnnouncement() {
		stubAdmin();
		stubPinLock();
		Announcement existing = announcement(ANNOUNCEMENT_ID, Instant.now(), null, false,
				AnnouncementType.RELEASE, "Title", "Content");
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(existing));
		when(announcementRepository.countByPinnedTrue()).thenReturn(5L);

		assertErrorCode(() -> service.pin(firebaseUser, ANNOUNCEMENT_ID),
				ErrorCode.ANNOUNCEMENT_PIN_LIMIT_REACHED);

		verify(announcementRepository, never()).save(any(Announcement.class));
	}

	@Test
	void pin_nonAdminIsRejectedBeforeLock() {
		User normalUser = user(3);
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(normalUser);

		assertErrorCode(() -> service.pin(firebaseUser, ANNOUNCEMENT_ID), ErrorCode.PLATFORM_ADMIN_REQUIRED);

		verifyNoInteractions(entityManager, announcementRepository);
	}

	@Test
	void delete_byAdminRemovesAnnouncementAndReturnsOlderNeighbourId() {
		stubAdmin();
		Announcement existing = announcement(ANNOUNCEMENT_ID, Instant.now(), null, false,
				AnnouncementType.GENERAL, "Title", "Content");
		Announcement older = announcement(5, Instant.now().minus(1, ChronoUnit.DAYS), null, false,
				AnnouncementType.GENERAL, "Older", "Content");
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(existing));
		when(announcementRepository.findOlder(any(Instant.class), any(Integer.class), any(Pageable.class)))
				.thenReturn(List.of(older));

		AnnouncementDeleteResult result = service.delete(firebaseUser, ANNOUNCEMENT_ID);

		assertThat(result.nextAnnouncementId()).isEqualTo(5);
		verify(announcementRepository).delete(existing);
	}

	@Test
	void delete_oldestAnnouncementReturnsNoNeighbour() {
		stubAdmin();
		Announcement existing = announcement(ANNOUNCEMENT_ID, Instant.now().minus(30, ChronoUnit.DAYS), null,
				false, AnnouncementType.GENERAL, "Title", "Content");
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(existing));
		when(announcementRepository.findOlder(any(Instant.class), any(Integer.class), any(Pageable.class)))
				.thenReturn(List.of());

		AnnouncementDeleteResult result = service.delete(firebaseUser, ANNOUNCEMENT_ID);

		assertThat(result.nextAnnouncementId()).isNull();
		verify(announcementRepository).delete(existing);
	}

	@Test
	void delete_pinnedAnnouncementIsAllowed() {
		stubAdmin();
		Announcement existing = announcement(ANNOUNCEMENT_ID, Instant.now(), null, true,
				AnnouncementType.RELEASE, "Title", "Content");
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(existing));
		when(announcementRepository.findOlder(any(Instant.class), any(Integer.class), any(Pageable.class)))
				.thenReturn(List.of());

		service.delete(firebaseUser, ANNOUNCEMENT_ID);

		verify(announcementRepository).delete(existing);
	}

	@Test
	void delete_missingAnnouncementReturnsNotFound() {
		stubAdmin();
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.empty());

		assertErrorCode(() -> service.delete(firebaseUser, ANNOUNCEMENT_ID), ErrorCode.ANNOUNCEMENT_NOT_FOUND);

		verify(announcementRepository, never()).delete(any(Announcement.class));
	}

	@Test
	void delete_nonAdminIsRejectedWithoutTouchingRepository() {
		User normalUser = user(3);
		when(authenticationService.findCurrentUser(firebaseUser)).thenReturn(normalUser);

		assertErrorCode(() -> service.delete(firebaseUser, ANNOUNCEMENT_ID), ErrorCode.PLATFORM_ADMIN_REQUIRED);

		verifyNoInteractions(announcementRepository);
	}

	@Test
	void unpin_clearsPinnedFlagWithoutChangingUpdatedAt() {
		stubAdmin();
		stubPinLock();
		Instant updatedAt = Instant.now().minus(3, ChronoUnit.DAYS);
		Announcement existing = announcement(ANNOUNCEMENT_ID, Instant.now().minus(10, ChronoUnit.DAYS),
				updatedAt, true, AnnouncementType.GENERAL, "Title", "Content");
		when(announcementRepository.findById(ANNOUNCEMENT_ID)).thenReturn(Optional.of(existing));
		when(announcementRepository.save(existing)).thenReturn(existing);

		AnnouncementDTO result = service.unpin(firebaseUser, ANNOUNCEMENT_ID);

		assertThat(result.pinned()).isFalse();
		assertThat(result.updatedAt()).isEqualTo(updatedAt);
	}
}
