package com.devclimb.admin;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.CommunityService;
import com.devclimb.community.DeleteCommunityRequest;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

@ExtendWith(MockitoExtension.class)
class AdminModerationServiceTest {

	private static final int ADMIN_ID = 1;
	private static final int TARGET_ID = 2;
	private static final int COMMUNITY_ID = 10;
	private static final int OWNER_ID = 3;
	private static final Instant NOW = Instant.parse("2026-12-01T00:00:00Z");

	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private UserRepository userRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private SystemWarnRepository systemWarnRepository;
	@Mock
	private AdminListRepository adminListRepository;
	@Mock
	private CommunityService communityService;
	@Mock
	private SessionRevocationService sessionRevocationService;

	private AdminModerationService service;
	private User admin;
	private User target;
	private Community community;

	@BeforeEach
	void setUp() {
		service = new AdminModerationService(authenticationService, userRepository, communityRepository,
				userCommunityRepository, systemWarnRepository, adminListRepository, communityService,
				sessionRevocationService, Clock.fixed(NOW, ZoneOffset.UTC));
		admin = user(ADMIN_ID);
		ReflectionTestUtils.setField(admin, "admin", true);
		target = user(TARGET_ID);
		community = community(COMMUNITY_ID, "algorithms", true, 3);
		lenient().when(authenticationService.findCurrentAdmin(any())).thenReturn(admin);
		lenient().when(userRepository.findById(TARGET_ID)).thenReturn(Optional.of(target));
		lenient().when(communityRepository.findById(COMMUNITY_ID)).thenReturn(Optional.of(community));
		lenient().when(userCommunityRepository.findOwnerUserIdOf(COMMUNITY_ID)).thenReturn(Optional.of(OWNER_ID));
		lenient().when(systemWarnRepository.save(any(SystemWarn.class))).thenAnswer(call -> call.getArgument(0));
	}

	private AdminWarnRequest warnRequest(String content, Integer durationDays) {
		return new AdminWarnRequest(ViolationType.SPAM, content, durationDays);
	}

	@Test
	void everyActionStartsByRequiringAnAdmin() {
		when(authenticationService.findCurrentAdmin(any())).thenThrow(new ApiException(ErrorCode.ADMIN_REQUIRED));

		assertErrorCode(() -> service.banUser(firebaseUser(), TARGET_ID, new AdminBanRequest(null, "x")),
				ErrorCode.ADMIN_REQUIRED);
		verify(userRepository, never()).findById(anyInt());
	}

	@Test
	void warnBelowTheLimitKeepsTheAccountOpen() {
		when(systemWarnRepository.countActiveOfUser(TARGET_ID, NOW)).thenReturn(3L);

		AdminWarnResultDTO result = service.warnUser(firebaseUser(), TARGET_ID, warnRequest(" spam links ", 30));

		assertThat(result.banned()).isFalse();
		assertThat(result.activeWarns()).isEqualTo(3);
		assertThat(target.isActive()).isTrue();
		ArgumentCaptor<SystemWarn> saved = ArgumentCaptor.forClass(SystemWarn.class);
		verify(systemWarnRepository).save(saved.capture());
		assertThat(saved.getValue().getReason()).isEqualTo("spam links");
		assertThat(saved.getValue().getCommunityId()).isNull();
		assertThat(saved.getValue().getWarneeId()).isEqualTo(TARGET_ID);
		assertThat(saved.getValue().getEndDate()).isEqualTo(NOW.plusSeconds(30L * 24 * 3600));
	}

	@Test
	void fourthActiveWarnBansTheUserAndRevokesTheirSessions() {
		when(systemWarnRepository.countActiveOfUser(TARGET_ID, NOW)).thenReturn(4L);

		AdminWarnResultDTO result = service.warnUser(firebaseUser(), TARGET_ID, warnRequest("again", null));

		assertThat(result.banned()).isTrue();
		assertThat(target.isActive()).isFalse();
		verify(userRepository).save(target);
		verify(sessionRevocationService).revokeAfterCommit(target.getFirebaseUid());
	}

	@Test
	void warnRejectsEmptyReasonAndBadDuration() {
		assertErrorCode(() -> service.warnUser(firebaseUser(), TARGET_ID, warnRequest("  ", 30)),
				ErrorCode.WARN_CONTENT_EMPTY);
		assertErrorCode(() -> service.warnUser(firebaseUser(), TARGET_ID, warnRequest("x".repeat(1001), 30)),
				ErrorCode.WARN_CONTENT_TOO_LONG);
		assertErrorCode(() -> service.warnUser(firebaseUser(), TARGET_ID, warnRequest("ok", 0)),
				ErrorCode.WARN_DURATION_INVALID);
		assertErrorCode(() -> service.warnUser(firebaseUser(), TARGET_ID, warnRequest("ok", 366)),
				ErrorCode.WARN_DURATION_INVALID);
		verify(systemWarnRepository, never()).save(any());
	}

	@Test
	void adminsAndYourselfCannotBeModerated() {
		User otherAdmin = user(5);
		ReflectionTestUtils.setField(otherAdmin, "admin", true);
		when(userRepository.findById(5)).thenReturn(Optional.of(otherAdmin));
		when(userRepository.findById(ADMIN_ID)).thenReturn(Optional.of(admin));

		assertErrorCode(() -> service.banUser(firebaseUser(), 5, new AdminBanRequest(null, "x")),
				ErrorCode.CANNOT_MODERATE_ADMIN);
		assertErrorCode(() -> service.banUser(firebaseUser(), ADMIN_ID, new AdminBanRequest(null, "x")),
				ErrorCode.CANNOT_MODERATE_SELF);
	}

	@Test
	void banWritesTheReasonRowAndLocksTheAccount() {
		service.banUser(firebaseUser(), TARGET_ID, new AdminBanRequest(ViolationType.HATE_SPEECH_OR_DISCRIMINATION, "slurs"));

		assertThat(target.isActive()).isFalse();
		ArgumentCaptor<SystemWarn> saved = ArgumentCaptor.forClass(SystemWarn.class);
		verify(systemWarnRepository).save(saved.capture());
		assertThat(saved.getValue().getType()).isEqualTo(ViolationType.HATE_SPEECH_OR_DISCRIMINATION);
		assertThat(saved.getValue().getEndDate()).isAfter(NOW.plusSeconds(10L * 365 * 24 * 3600));
		verify(sessionRevocationService).revokeAfterCommit(target.getFirebaseUid());
	}

	@Test
	void banTwiceAndUnbanActiveAreConflicts() {
		target.ban();
		assertErrorCode(() -> service.banUser(firebaseUser(), TARGET_ID, new AdminBanRequest(null, "x")),
				ErrorCode.TARGET_ALREADY_BANNED);

		target.unban();
		assertErrorCode(() -> service.unbanUser(firebaseUser(), TARGET_ID), ErrorCode.TARGET_NOT_BANNED);
	}

	@Test
	void unbanReopensTheAccountAndResetsTheWarnCounter() {
		target.ban();

		service.unbanUser(firebaseUser(), TARGET_ID);

		assertThat(target.isActive()).isTrue();
		verify(systemWarnRepository).deactivateAllOfUser(TARGET_ID);
	}

	@Test
	void communityWarnTargetsTheOwnerAndFreezesPastTheLimit() {
		when(systemWarnRepository.countActiveOfCommunity(COMMUNITY_ID, NOW)).thenReturn(4L);

		AdminWarnResultDTO result = service.warnCommunity(firebaseUser(), COMMUNITY_ID, warnRequest("scam", 30));

		assertThat(result.banned()).isTrue();
		assertThat(community.isActive()).isFalse();
		ArgumentCaptor<SystemWarn> saved = ArgumentCaptor.forClass(SystemWarn.class);
		verify(systemWarnRepository).save(saved.capture());
		assertThat(saved.getValue().getCommunityId()).isEqualTo(COMMUNITY_ID);
		assertThat(saved.getValue().getWarneeId()).isEqualTo(OWNER_ID);
	}

	@Test
	void communityWithoutOwnerCanStillBeWarnedAndBanned() {
		when(userCommunityRepository.findOwnerUserIdOf(COMMUNITY_ID)).thenReturn(Optional.empty());

		service.warnCommunity(firebaseUser(), COMMUNITY_ID, warnRequest("scam", 30));
		service.banCommunity(firebaseUser(), COMMUNITY_ID, new AdminBanRequest(null, "abandoned spam"));

		ArgumentCaptor<SystemWarn> saved = ArgumentCaptor.forClass(SystemWarn.class);
		verify(systemWarnRepository, org.mockito.Mockito.times(2)).save(saved.capture());
		assertThat(saved.getAllValues()).allSatisfy(warn -> assertThat(warn.getWarneeId()).isEqualTo(ADMIN_ID));
		assertThat(community.isActive()).isFalse();
	}

	@Test
	void banAndUnbanCommunityFlipTheActiveFlag() {
		service.banCommunity(firebaseUser(), COMMUNITY_ID, new AdminBanRequest(null, "illegal content"));
		assertThat(community.isActive()).isFalse();

		service.unbanCommunity(firebaseUser(), COMMUNITY_ID);
		assertThat(community.isActive()).isTrue();
		verify(systemWarnRepository).deactivateAllOfCommunity(COMMUNITY_ID);
	}

	@Test
	void deleteCommunityNeedsTheExactNameThenRemovesEverything() {
		assertErrorCode(() -> service.deleteCommunity(firebaseUser(), COMMUNITY_ID, new DeleteCommunityRequest("nope")),
				ErrorCode.DELETE_CONFIRMATION_MISMATCH);
		verify(communityService, never()).deleteWithData(anyInt());

		service.deleteCommunity(firebaseUser(), COMMUNITY_ID, new DeleteCommunityRequest("algorithms"));

		verify(communityService).deleteWithData(COMMUNITY_ID);
	}

	@Test
	void searchTreatsLikeWildcardsAsPlainText() {
		when(adminListRepository.searchUsers(any(), any(), any(), any())).thenReturn(Page.empty());
		ArgumentCaptor<String> pattern = ArgumentCaptor.forClass(String.class);

		service.listUsers(firebaseUser(), " 50%_a\\b ", "all", 0, 20);

		verify(adminListRepository).searchUsers(pattern.capture(), any(), any(), any());
		assertThat(pattern.getValue()).isEqualTo("%50\\%\\_a\\\\b%");
	}

	@Test
	void listFiltersRejectUnknownStatus() {
		assertErrorCode(() -> service.listUsers(firebaseUser(), "", "weird", 0, 20), ErrorCode.INVALID_REQUEST);
	}
}
