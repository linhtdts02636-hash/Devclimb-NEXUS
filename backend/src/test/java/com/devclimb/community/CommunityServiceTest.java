package com.devclimb.community;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.membership;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.config.R2Properties;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.ctag.CtagService;
import com.devclimb.role.CommunityAccessService;
import com.devclimb.role.RoleService;
import com.devclimb.upload.AttachmentCleanupService;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của cộng đồng dịch vụ bằng JUnit 5 và Mockito.
class CommunityServiceTest {

	private static final int USER_ID = 5;
	private static final int COMMUNITY_ID = 10;
	private static final String COMMUNITY_NAME = "algorithms";

	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private RoleService roleService;
	@Mock
	private CommunityAccessService communityAccessService;
	@Mock
	private AttachmentCleanupService attachmentCleanupService;
	@Mock
	private CtagService ctagService;

	private CommunityService communityService;
	private Community publicCommunity;

	@BeforeEach
	void setUp() {
		R2Properties r2Properties = new R2Properties("account", "key", "secret", "bucket", "https://cdn.example.com");
		communityService = new CommunityService(communityRepository, userCommunityRepository, authenticationService,
				r2Properties, roleService, communityAccessService, attachmentCleanupService, ctagService);
		publicCommunity = community(COMMUNITY_ID, COMMUNITY_NAME, true, 3);
		when(authenticationService.findCurrentUser(any())).thenReturn(user(USER_ID));
		// lenient vì test cộng đồng riêng tư tra một tên khác.
		lenient().when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME)).thenReturn(Optional.of(publicCommunity));
	}

	private void givenMembership(UserCommunity membership) {
		when(userCommunityRepository.findById(new UserCommunityId(USER_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(membership));
	}

	// Tình huống: bị cấm người dùng không thể join again. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void bannedUserCannotJoinAgain() {
		UserCommunity banned = membership(USER_ID, COMMUNITY_ID, false);
		banned.ban();
		givenMembership(banned);

		assertErrorCode(() -> communityService.join(firebaseUser(), COMMUNITY_NAME), ErrorCode.USER_BANNED);
		verify(userCommunityRepository, never()).save(any());
		verify(roleService, never()).assignDefaultRole(any(), any());
	}

	// Tình huống: bị cấm người dùng không thể see hoặc join aprivate cộng đồng. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void bannedUserCannotSeeOrJoinAPrivateCommunity() {
		Community privateCommunity = community(COMMUNITY_ID, "secret", false, 3);
		when(communityRepository.findByNameAndActiveTrue("secret")).thenReturn(Optional.of(privateCommunity));
		UserCommunity banned = membership(USER_ID, COMMUNITY_ID, false);
		banned.ban();
		givenMembership(banned);

		assertErrorCode(() -> communityService.join(firebaseUser(), "secret"), ErrorCode.COMMUNITY_NOT_FOUND);
	}

	// Tình huống: hiện tại thành viên không thể join hai lần. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void currentMemberCannotJoinTwice() {
		givenMembership(membership(USER_ID, COMMUNITY_ID, false));

		assertErrorCode(() -> communityService.join(firebaseUser(), COMMUNITY_NAME), ErrorCode.ALREADY_MEMBER);
		verify(userCommunityRepository, never()).save(any());
	}

	// Tình huống: person who left earlier joins again trên the cùng bản ghi. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void personWhoLeftEarlierJoinsAgainOnTheSameRow() {
		UserCommunity former = membership(USER_ID, COMMUNITY_ID, false);
		former.leave();
		givenMembership(former);

		communityService.join(firebaseUser(), COMMUNITY_NAME);

		assertThat(former.isMember()).isTrue();
		assertThat(former.isBanned()).isFalse();
		verify(userCommunityRepository).save(former);
		verify(roleService).assignDefaultRole(USER_ID, COMMUNITY_ID);
	}

	// Tình huống: đầu tiên time join tạo amember bản ghi có the default vai trò. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void firstTimeJoinCreatesAMemberRowWithTheDefaultRole() {
		when(userCommunityRepository.findById(new UserCommunityId(USER_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		communityService.join(firebaseUser(), COMMUNITY_NAME);

		ArgumentCaptor<UserCommunity> saved = ArgumentCaptor.forClass(UserCommunity.class);
		verify(userCommunityRepository).save(saved.capture());
		assertThat(saved.getValue().isMember()).isTrue();
		assertThat(saved.getValue().isOwner()).isFalse();
		verify(roleService).assignDefaultRole(USER_ID, COMMUNITY_ID);
	}

	// Tình huống: leaving keeps the bản ghi but xóa membership và vai trò. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void leavingKeepsTheRowButClearsMembershipAndRoles() {
		UserCommunity member = membership(USER_ID, COMMUNITY_ID, false);
		givenMembership(member);

		communityService.leave(firebaseUser(), COMMUNITY_NAME);

		assertThat(member.isMember()).isFalse();
		assertThat(member.isBanned()).isFalse();
		verify(userCommunityRepository).save(member);
		verify(userCommunityRepository, never()).delete(any());
		verify(roleService).clearRolesOf(USER_ID, COMMUNITY_ID);
	}

	// Tình huống: chủ sở hữu không thể leave. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void ownerCannotLeave() {
		givenMembership(membership(USER_ID, COMMUNITY_ID, true));

		assertErrorCode(() -> communityService.leave(firebaseUser(), COMMUNITY_NAME), ErrorCode.OWNER_CANNOT_LEAVE);
		verify(roleService, never()).clearRolesOf(any(), any());
	}

	// Tình huống: person who đã left không thể leave again. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void personWhoAlreadyLeftCannotLeaveAgain() {
		UserCommunity former = membership(USER_ID, COMMUNITY_ID, false);
		former.leave();
		givenMembership(former);

		assertErrorCode(() -> communityService.leave(firebaseUser(), COMMUNITY_NAME), ErrorCode.NOT_A_MEMBER);
	}

	// Tình huống: không chủ sở hữu không thể cập nhật the cộng đồng. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void nonOwnerCannotUpdateTheCommunity() {
		givenMembership(membership(USER_ID, COMMUNITY_ID, false));
		UpdateCommunityRequest request = new UpdateCommunityRequest(null, "About", true, null, null, null);

		assertErrorCode(() -> communityService.update(firebaseUser(), COMMUNITY_NAME, request),
				ErrorCode.COMMUNITY_FORBIDDEN);
	}

	// Tình huống: former chủ sở hữu bản ghi that là không amember không thể cập nhật. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void formerOwnerRowThatIsNotAMemberCannotUpdate() {
		UserCommunity former = membership(USER_ID, COMMUNITY_ID, false);
		former.leave();
		givenMembership(former);
		UpdateCommunityRequest request = new UpdateCommunityRequest(null, "About", true, null, null, null);

		assertErrorCode(() -> communityService.update(firebaseUser(), COMMUNITY_NAME, request),
				ErrorCode.COMMUNITY_FORBIDDEN);
	}

	// Tình huống: tạo normalizes tên và assigns chủ sở hữu vai trò. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void create_normalizesNameAndAssignsOwnerRole() {
		when(communityRepository.existsByName("algo-club")).thenReturn(false);
		when(communityRepository.saveAndFlush(any(Community.class))).thenAnswer(inv -> {
			Community saved = inv.getArgument(0);
			ReflectionTestUtils.setField(saved, "id", 99);
			return saved;
		});

		CommunityDTO created = communityService.create(firebaseUser(),
				new CreateCommunityRequest("  Algo-Club  ", "  Learn together  ", true,
						"https://cdn.example.com/communities/5/icon.png", null, null));

		assertThat(created.name()).isEqualTo("algo-club");
		assertThat(created.shoutout()).isEqualTo("Learn together");
		assertThat(created.membership().isOwner()).isTrue();
		verify(roleService).assignOwnerRole(USER_ID, 99);
	}

	// Tình huống: tạo từ chối không hợp lệ tên trùng tên long shoutout và bên ngoài ảnh. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void create_rejectsInvalidNameDuplicateNameLongShoutoutAndExternalImage() {
		assertErrorCode(() -> communityService.create(firebaseUser(),
				new CreateCommunityRequest("-bad-", null, true, null, null, null)), ErrorCode.COMMUNITY_NAME_INVALID);

		when(communityRepository.existsByName("taken")).thenReturn(true);
		assertErrorCode(() -> communityService.create(firebaseUser(),
				new CreateCommunityRequest("taken", null, true, null, null, null)), ErrorCode.COMMUNITY_NAME_TAKEN);

		when(communityRepository.existsByName("valid-name")).thenReturn(false);
		assertErrorCode(() -> communityService.create(firebaseUser(),
				new CreateCommunityRequest("valid-name", "a".repeat(301), true, null, null, null)),
				ErrorCode.COMMUNITY_SHOUTOUT_TOO_LONG);

		assertErrorCode(() -> communityService.create(firebaseUser(),
				new CreateCommunityRequest("valid-name", null, true, "https://evil.example.com/a.png", null, null)),
				ErrorCode.IMAGE_URL_INVALID);
	}

	// Tình huống: lấy hides riêng tư cộng đồng từ không thành viên. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void get_hidesPrivateCommunityFromNonMembers() {
		CommunityDTO privateView = CommunityDTO.of(community(20, "secret", false, 3), 1, false, false);
		when(communityRepository.findViewableByName("secret", USER_ID)).thenReturn(Optional.of(privateView));

		assertErrorCode(() -> communityService.get(firebaseUser(), "secret"), ErrorCode.COMMUNITY_NOT_FOUND);
	}

	// Tình huống: danh sách bằng ids trả về rỗng cho rỗng danh sách và từ chối trên giới hạn. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void listByIds_returnsEmptyForEmptyListAndRejectsOverLimit() {
		assertThat(communityService.listByIds(firebaseUser(), List.of())).isEmpty();

		List<Integer> tooMany = java.util.stream.IntStream.rangeClosed(1, 21).boxed().toList();
		assertErrorCode(() -> communityService.listByIds(firebaseUser(), tooMany), ErrorCode.TOO_MANY_IDS);
	}

	// Tình huống: cập nhật allows chủ sở hữu đến rename và cập nhật fields. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void update_allowsOwnerToRenameAndUpdateFields() {
		givenMembership(membership(USER_ID, COMMUNITY_ID, true));
		when(communityRepository.existsByName("new-algo")).thenReturn(false);
		when(userCommunityRepository.countByIdCommunityIdAndMemberTrue(COMMUNITY_ID)).thenReturn(4L);

		CommunityDTO updated = communityService.update(firebaseUser(), COMMUNITY_NAME,
				new UpdateCommunityRequest("new-algo", "Updated", false, null, null, null));

		assertThat(updated.name()).isEqualTo("new-algo");
		assertThat(updated.shoutout()).isEqualTo("Updated");
		assertThat(updated.isPublic()).isFalse();
		assertThat(updated.memberCount()).isEqualTo(4);
	}

	// Tình huống: xoá requires chủ sở hữu và exact confirmation trước cascading. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void delete_requiresOwnerAndExactConfirmationBeforeCascading() {
		givenMembership(membership(USER_ID, COMMUNITY_ID, false));
		assertErrorCode(() -> communityService.delete(firebaseUser(), COMMUNITY_NAME,
				new DeleteCommunityRequest(COMMUNITY_NAME)), ErrorCode.COMMUNITY_FORBIDDEN);

		givenMembership(membership(USER_ID, COMMUNITY_ID, true));
		assertErrorCode(() -> communityService.delete(firebaseUser(), COMMUNITY_NAME,
				new DeleteCommunityRequest("wrong")), ErrorCode.DELETE_CONFIRMATION_MISMATCH);

		communityService.delete(firebaseUser(), COMMUNITY_NAME, new DeleteCommunityRequest(COMMUNITY_NAME));
		verify(attachmentCleanupService).removeFilesOfCommunity(COMMUNITY_ID);
		verify(roleService).deleteCustomRolesOf(COMMUNITY_ID);
		verify(communityRepository).deleteCommunityRow(COMMUNITY_ID);
	}
}
