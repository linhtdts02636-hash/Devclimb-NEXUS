package com.devclimb.role;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.membership;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.UserCommunity;
import com.devclimb.community.UserCommunityId;
import com.devclimb.community.UserCommunityRepository;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của cộng đồng truy cập dịch vụ bằng JUnit 5 và Mockito.
class CommunityAccessServiceTest {

	private static final int COMMUNITY_ID = 10;
	private static final int ACTOR_ID = 1;
	private static final int TARGET_ID = 2;

	@Mock
	private UserCommunityRepository userCommunityRepository;
	@Mock
	private RoleRepository roleRepository;
	@InjectMocks
	private CommunityAccessService communityAccessService;

	private void givenMembership(UserCommunity membership) {
		when(userCommunityRepository.findById(membership.getId())).thenReturn(Optional.of(membership));
	}

	private void givenRolePermissions(int userId, CommunityPermission... permissions) {
		when(roleRepository.findPermissionsHeldBy(userId, COMMUNITY_ID)).thenReturn(List.of(permissions));
	}

	// Tình huống: chủ sở hữu có every quyền including moderation ones. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void ownerHasEveryPermissionIncludingModerationOnes() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, true));

		Set<CommunityPermission> permissions = communityAccessService.permissionsOf(ACTOR_ID, COMMUNITY_ID);

		assertThat(permissions).isEqualTo(EnumSet.allOf(CommunityPermission.class));
		assertThat(permissions).contains(CommunityPermission.WARN_MEMBERS, CommunityPermission.BAN_MEMBERS,
				CommunityPermission.ATTACH_FILES);
	}

	// Tình huống: person không có membership bản ghi không có permissions. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void personWithoutMembershipRowHasNoPermissions() {
		when(userCommunityRepository.findById(new UserCommunityId(ACTOR_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		assertThat(communityAccessService.permissionsOf(ACTOR_ID, COMMUNITY_ID)).isEmpty();
	}

	// Tình huống: thành viên who left không có permissions và vai trò là không even loaded. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void memberWhoLeftHasNoPermissionsAndRolesAreNotEvenLoaded() {
		UserCommunity membership = membership(ACTOR_ID, COMMUNITY_ID, false);
		membership.leave();
		givenMembership(membership);

		assertThat(communityAccessService.permissionsOf(ACTOR_ID, COMMUNITY_ID)).isEmpty();
		verifyNoInteractions(roleRepository);
	}

	// Tình huống: bị cấm thành viên không có permissions. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void bannedMemberHasNoPermissions() {
		UserCommunity membership = membership(ACTOR_ID, COMMUNITY_ID, false);
		membership.ban();
		givenMembership(membership);

		assertThat(communityAccessService.permissionsOf(ACTOR_ID, COMMUNITY_ID)).isEmpty();
		verifyNoInteractions(roleRepository);
	}

	// Tình huống: thành viên lấy the union của their vai trò permissions. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void memberGetsTheUnionOfTheirRolePermissions() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenRolePermissions(ACTOR_ID, CommunityPermission.ATTACH_FILES, CommunityPermission.WARN_MEMBERS,
				CommunityPermission.ATTACH_FILES);

		assertThat(communityAccessService.permissionsOf(ACTOR_ID, COMMUNITY_ID))
				.containsExactlyInAnyOrder(CommunityPermission.ATTACH_FILES, CommunityPermission.WARN_MEMBERS);
	}

	// Tình huống: require quyền từ chối thành viên không có it. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void requirePermissionRejectsMemberWithoutIt() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenRolePermissions(ACTOR_ID, CommunityPermission.PIN_POSTS);

		assertErrorCode(
				() -> communityAccessService.requirePermission(ACTOR_ID, COMMUNITY_ID, CommunityPermission.ATTACH_FILES),
				ErrorCode.PERMISSION_DENIED);
	}

	// Tình huống: require moderation trên trả về the đối tượng khi actor outranks them. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void requireModerationOverReturnsTheTargetWhenActorOutranksThem() {
		UserCommunity target = membership(TARGET_ID, COMMUNITY_ID, false);
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenMembership(target);
		givenRolePermissions(ACTOR_ID, CommunityPermission.WARN_MEMBERS, CommunityPermission.PIN_POSTS);
		givenRolePermissions(TARGET_ID, CommunityPermission.PIN_POSTS);

		UserCommunity result = communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.WARN_MEMBERS);

		assertThat(result).isSameAs(target);
	}

	// Tình huống: require moderation trên từ chối actor không có the required quyền. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void requireModerationOverRejectsActorWithoutTheRequiredPermission() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenRolePermissions(ACTOR_ID, CommunityPermission.PIN_POSTS);

		assertErrorCode(() -> communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.BAN_MEMBERS), ErrorCode.PERMISSION_DENIED);
	}

	// Tình huống: require moderation trên từ chối bản thân đối tượng. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void requireModerationOverRejectsSelfTarget() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenRolePermissions(ACTOR_ID, CommunityPermission.WARN_MEMBERS);

		assertErrorCode(() -> communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, ACTOR_ID,
				CommunityPermission.WARN_MEMBERS), ErrorCode.MEMBER_PROTECTED);
	}

	// Tình huống: require moderation trên từ chối the chủ sở hữu. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void requireModerationOverRejectsTheOwner() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenMembership(membership(TARGET_ID, COMMUNITY_ID, true));
		givenRolePermissions(ACTOR_ID, CommunityPermission.BAN_MEMBERS);

		assertErrorCode(() -> communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.BAN_MEMBERS), ErrorCode.MEMBER_PROTECTED);
	}

	// Tình huống: require moderation trên từ chối không xác định đối tượng. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void requireModerationOverRejectsUnknownTarget() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenRolePermissions(ACTOR_ID, CommunityPermission.WARN_MEMBERS);
		when(userCommunityRepository.findById(new UserCommunityId(TARGET_ID, COMMUNITY_ID)))
				.thenReturn(Optional.empty());

		assertErrorCode(() -> communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.WARN_MEMBERS), ErrorCode.MEMBER_NOT_FOUND);
	}

	// Tình huống: require moderation trên từ chối đối tượng có permissions the actor lacks. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void requireModerationOverRejectsTargetWithPermissionsTheActorLacks() {
		givenMembership(membership(ACTOR_ID, COMMUNITY_ID, false));
		givenMembership(membership(TARGET_ID, COMMUNITY_ID, false));
		givenRolePermissions(ACTOR_ID, CommunityPermission.WARN_MEMBERS);
		givenRolePermissions(TARGET_ID, CommunityPermission.BAN_MEMBERS);

		assertErrorCode(() -> communityAccessService.requireModerationOver(ACTOR_ID, COMMUNITY_ID, TARGET_ID,
				CommunityPermission.WARN_MEMBERS), ErrorCode.PERMISSION_DENIED);
	}
}
