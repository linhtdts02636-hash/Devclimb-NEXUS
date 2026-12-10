package com.devclimb.moderation;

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

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.Community;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.user.User;
import com.devclimb.user.UserRepository;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của cảnh báo giới hạn dịch vụ bằng JUnit 5 và Mockito.
class WarnLimitServiceTest {

	private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");
	private static final int OWNER_ID = 1;
	private static final int FIRST_MEMBER_ID = 2;
	private static final int SECOND_MEMBER_ID = 3;
	private static final int COMMUNITY_ID = 10;
	private static final String COMMUNITY_NAME = "algorithms";

	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private CommunityWarnRepository communityWarnRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private UserRepository userRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private BanService banService;

	private WarnLimitService warnLimitService;
	private Community community;
	private final List<CommunityWarn> activeWarns = new ArrayList<>();
	private int nextWarnId = 100;

	@BeforeEach
	void setUp() {
		warnLimitService = new WarnLimitService(communityRepository, communityWarnRepository, userCommunityRepository,
				userRepository, authenticationService, banService, Clock.fixed(NOW, ZoneOffset.UTC));
		community = community(COMMUNITY_ID, COMMUNITY_NAME, true, 5);
		lenient().when(authenticationService.findCurrentUser(any())).thenReturn(user(OWNER_ID));
		lenient().when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME)).thenReturn(Optional.of(community));
		lenient().when(userCommunityRepository.findById(new UserCommunityId(OWNER_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(membership(OWNER_ID, COMMUNITY_ID, true)));
		lenient().when(communityWarnRepository.findByCommunityIdAndEndDateAfterOrderByStartDateAsc(COMMUNITY_ID, NOW))
				.thenReturn(activeWarns);
		// Trả về người dùng có sẵn tên theo từng id được hỏi.
		lenient().when(userRepository.findAllById(any())).thenAnswer(call -> {
			List<User> users = new ArrayList<>();
			for (Integer id : (Iterable<Integer>) call.getArgument(0)) {
				users.add(user(id));
			}
			return users;
		});
	}

	private List<CommunityWarn> givenActiveWarns(int userId, int count) {
		List<CommunityWarn> created = new ArrayList<>();
		for (int index = 0; index < count; index++) {
			CommunityWarn warn = new CommunityWarn(userId, OWNER_ID, COMMUNITY_ID, "reason " + index,
					NOW.minusSeconds(1000 - index), NOW.plusSeconds(1000));
			ReflectionTestUtils.setField(warn, "id", nextWarnId++);
			created.add(warn);
		}
		activeWarns.addAll(created);
		return created;
	}

	private UserCommunity givenCurrentMember(int userId) {
		UserCommunity member = membership(userId, COMMUNITY_ID, false);
		lenient().when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(userId, COMMUNITY_ID))
				.thenReturn(true);
		lenient().when(userCommunityRepository.findById(new UserCommunityId(userId, COMMUNITY_ID)))
				.thenReturn(Optional.of(member));
		lenient().when(userRepository.findById(userId)).thenReturn(Optional.of(user(userId)));
		return member;
	}

	private List<Integer> idsOf(List<CommunityWarn> warns) {
		return warns.stream().map(CommunityWarn::getId).toList();
	}

	// Tình huống: xem trước liệt kê chỉ thành viên có nhiều hơn cảnh báo còn hiệu lực hơn the giới hạn mới. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void previewListsOnlyMembersWithMoreActiveWarnsThanTheNewLimit() {
		givenCurrentMember(FIRST_MEMBER_ID);
		givenCurrentMember(SECOND_MEMBER_ID);
		givenActiveWarns(FIRST_MEMBER_ID, 5);
		givenActiveWarns(SECOND_MEMBER_ID, 3);

		List<OverLimitMemberDTO> result = warnLimitService.listOverLimit(firebaseUser(), COMMUNITY_NAME, 3);

		assertThat(result).hasSize(1);
		assertThat(result.get(0).userId()).isEqualTo(FIRST_MEMBER_ID);
		assertThat(result.get(0).warnings()).hasSize(5);
		assertThat(result.get(0).warnings().get(0).content()).isEqualTo("reason 0");
	}

	// Tình huống: xem trước là rỗng khi không ai là trên the giới hạn mới. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void previewIsEmptyWhenNobodyIsOverTheNewLimit() {
		givenCurrentMember(FIRST_MEMBER_ID);
		givenActiveWarns(FIRST_MEMBER_ID, 3);

		assertThat(warnLimitService.listOverLimit(firebaseUser(), COMMUNITY_NAME, 3)).isEmpty();
	}

	// Tình huống: xem trước ignores people who là không longer thành viên. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void previewIgnoresPeopleWhoAreNoLongerMembers() {
		givenActiveWarns(FIRST_MEMBER_ID, 5);
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(FIRST_MEMBER_ID, COMMUNITY_ID))
				.thenReturn(false);

		assertThat(warnLimitService.listOverLimit(firebaseUser(), COMMUNITY_NAME, 3)).isEmpty();
	}

	// Tình huống: lowering the giới hạn và keeping every cảnh báo bans the person trên it. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void loweringTheLimitAndKeepingEveryWarnBansThePersonOverIt() {
		UserCommunity member = givenCurrentMember(FIRST_MEMBER_ID);
		givenActiveWarns(FIRST_MEMBER_ID, 5);

		MaxWarnsChangeDTO result = warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME,
				new ChangeMaxWarnsRequest(3, List.of()));

		assertThat(community.getMaxWarns()).isEqualTo(3);
		verify(banService).banMember(member);
		assertThat(result.bannedMembers()).extracting(banned -> banned.userId()).containsExactly(FIRST_MEMBER_ID);
	}

	// Tình huống: removing enough cảnh báo brings the person đến the giới hạn mới so they là không bị cấm. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void removingEnoughWarnsBringsThePersonToTheNewLimitSoTheyAreNotBanned() {
		givenCurrentMember(FIRST_MEMBER_ID);
		List<CommunityWarn> warns = givenActiveWarns(FIRST_MEMBER_ID, 5);

		MaxWarnsChangeDTO result = warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME,
				new ChangeMaxWarnsRequest(3, idsOf(warns.subList(0, 2))));

		assertThat(community.getMaxWarns()).isEqualTo(3);
		verify(banService, never()).banMember(any());
		assertThat(result.bannedMembers()).isEmpty();
	}

	// Tình huống: removing too few cảnh báo still bans the person. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void removingTooFewWarnsStillBansThePerson() {
		UserCommunity member = givenCurrentMember(FIRST_MEMBER_ID);
		List<CommunityWarn> warns = givenActiveWarns(FIRST_MEMBER_ID, 5);

		warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME,
				new ChangeMaxWarnsRequest(3, idsOf(warns.subList(0, 1))));

		verify(banService).banMember(member);
	}

	// Tình huống: removing every cảnh báo được phép. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void removingEveryWarnIsAllowed() {
		givenCurrentMember(FIRST_MEMBER_ID);
		List<CommunityWarn> warns = givenActiveWarns(FIRST_MEMBER_ID, 5);

		warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME, new ChangeMaxWarnsRequest(3, idsOf(warns)));

		verify(banService, never()).banMember(any());
	}

	// Tình huống: each person là judged separately. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito.
	@Test
	void eachPersonIsJudgedSeparately() {
		UserCommunity kept = givenCurrentMember(FIRST_MEMBER_ID);
		UserCommunity banned = givenCurrentMember(SECOND_MEMBER_ID);
		List<CommunityWarn> keptWarns = givenActiveWarns(FIRST_MEMBER_ID, 4);
		givenActiveWarns(SECOND_MEMBER_ID, 4);

		warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME,
				new ChangeMaxWarnsRequest(3, idsOf(keptWarns.subList(0, 1))));

		verify(banService, never()).banMember(kept);
		verify(banService).banMember(banned);
	}

	// Tình huống: được xoá cảnh báo là ended now but không đã xoá. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void removedWarnsAreEndedNowButNotDeleted() {
		givenCurrentMember(FIRST_MEMBER_ID);
		List<CommunityWarn> warns = givenActiveWarns(FIRST_MEMBER_ID, 4);

		warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME,
				new ChangeMaxWarnsRequest(3, List.of(warns.get(0).getId())));

		assertThat(warns.get(0).getEndDate()).isEqualTo(NOW);
		assertThat(warns.get(1).getEndDate()).isEqualTo(NOW.plusSeconds(1000));
		verify(communityWarnRepository, never()).delete(any());
		verify(communityWarnRepository, never()).deleteAll(any());
	}

	// Tình huống: cảnh báo that là không đang hoạt động trong this cộng đồng bị từ chối và nothing thay đổi. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void warnThatIsNotActiveInThisCommunityIsRejectedAndNothingChanges() {
		givenCurrentMember(FIRST_MEMBER_ID);
		givenActiveWarns(FIRST_MEMBER_ID, 5);

		assertErrorCode(() -> warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME,
				new ChangeMaxWarnsRequest(3, List.of(999999))), ErrorCode.WARN_NOT_FOUND);
		verify(banService, never()).banMember(any());
		assertThat(community.getMaxWarns()).isEqualTo(5);
	}

	// Tình huống: raising the giới hạn bans không ai. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void raisingTheLimitBansNobody() {
		givenCurrentMember(FIRST_MEMBER_ID);
		givenActiveWarns(FIRST_MEMBER_ID, 5);

		MaxWarnsChangeDTO result = warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME,
				new ChangeMaxWarnsRequest(8, null));

		assertThat(community.getMaxWarns()).isEqualTo(8);
		assertThat(result.bannedMembers()).isEmpty();
		verify(banService, never()).banMember(any());
	}

	// Tình huống: giới hạn boundaries được chấp nhận. Thiết lập: truyền bộ tham số đầu vào được khai báo cho test rồi thiết lập mock/dữ liệu. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@ParameterizedTest
	@ValueSource(ints = { 1, 20 })
	void limitBoundariesAreAccepted(int limit) {
		warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME, new ChangeMaxWarnsRequest(limit, null));

		assertThat(community.getMaxWarns()).isEqualTo(limit);
	}

	// Tình huống: giới hạn bên ngoài một đến hai mươi bị từ chối. Thiết lập: truyền bộ tham số đầu vào được khai báo cho test rồi thiết lập mock/dữ liệu. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, giá trị, trạng thái hoặc dữ liệu trả về.
	@ParameterizedTest
	@ValueSource(ints = { 0, -1, 21, 100 })
	void limitOutsideOneToTwentyIsRejected(int limit) {
		assertErrorCode(() -> warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME,
				new ChangeMaxWarnsRequest(limit, null)), ErrorCode.MAX_WARNS_INVALID);
		assertErrorCode(() -> warnLimitService.listOverLimit(firebaseUser(), COMMUNITY_NAME, limit),
				ErrorCode.MAX_WARNS_INVALID);
		assertThat(community.getMaxWarns()).isEqualTo(5);
	}

	// Tình huống: thiếu giới hạn bị từ chối. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void missingLimitIsRejected() {
		assertErrorCode(() -> warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME,
				new ChangeMaxWarnsRequest(null, null)), ErrorCode.MAX_WARNS_INVALID);
	}

	// Tình huống: chỉ the chủ sở hữu có thể thay đổi hoặc xem trước the giới hạn. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void onlyTheOwnerCanChangeOrPreviewTheLimit() {
		when(userCommunityRepository.findById(new UserCommunityId(OWNER_ID, COMMUNITY_ID)))
				.thenReturn(Optional.of(membership(OWNER_ID, COMMUNITY_ID, false)));

		assertErrorCode(() -> warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME,
				new ChangeMaxWarnsRequest(3, null)), ErrorCode.COMMUNITY_FORBIDDEN);
		assertErrorCode(() -> warnLimitService.listOverLimit(firebaseUser(), COMMUNITY_NAME, 3),
				ErrorCode.COMMUNITY_FORBIDDEN);
		assertThat(community.getMaxWarns()).isEqualTo(5);
	}

	// Tình huống: không xác định cộng đồng bị từ chối. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void unknownCommunityIsRejected() {
		when(communityRepository.findByNameAndActiveTrue(COMMUNITY_NAME)).thenReturn(Optional.empty());

		assertErrorCode(() -> warnLimitService.changeLimit(firebaseUser(), COMMUNITY_NAME,
				new ChangeMaxWarnsRequest(3, null)), ErrorCode.COMMUNITY_NOT_FOUND);
	}

	// Tình huống: ending awarn right sau it started keeps end date sau start date. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void endingAWarnRightAfterItStartedKeepsEndDateAfterStartDate() {
		CommunityWarn warn = new CommunityWarn(FIRST_MEMBER_ID, OWNER_ID, COMMUNITY_ID, "reason", NOW,
				NOW.plusSeconds(1000));

		warn.endNow(NOW);

		assertThat(warn.getEndDate()).isAfter(warn.getStartDate());
	}
}
