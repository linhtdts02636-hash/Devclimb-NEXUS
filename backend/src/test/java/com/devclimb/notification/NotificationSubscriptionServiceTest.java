package com.devclimb.notification;

import static com.devclimb.support.TestData.assertErrorCode;
import static com.devclimb.support.TestData.community;
import static com.devclimb.support.TestData.firebaseUser;
import static com.devclimb.support.TestData.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.devclimb.auth.AuthenticationService;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.community.CommunityRepository;
import com.devclimb.community.UserCommunityRepository;
import com.devclimb.user.UserRepository;

@ExtendWith(MockitoExtension.class)
// Lớp này kiểm thử các kịch bản của thông báo đăng ký dịch vụ bằng JUnit 5 và Mockito.
class NotificationSubscriptionServiceTest {

	private static final int USER_ID = 1;
	private static final int COMMUNITY_ID = 10;

	@Mock
	private NotificationSubscriptionRepository subscriptionRepository;
	@Mock
	private AuthenticationService authenticationService;
	@Mock
	private UserRepository userRepository;
	@Mock
	private CommunityRepository communityRepository;
	@Mock
	private UserCommunityRepository userCommunityRepository;
	@InjectMocks
	private NotificationSubscriptionService service;

	@BeforeEach
	void setUp() {
		when(authenticationService.findCurrentUser(any())).thenReturn(user(USER_ID));
	}

	// Tình huống: không thể ring your của mình bell. Thiết lập: sử dụng mock, dữ liệu giả và stubbing phù hợp. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void cannotRingYourOwnBell() {
		assertErrorCode(() -> service.ringUserBell(firebaseUser(), USER_ID), ErrorCode.CANNOT_FOLLOW_SELF);
		verify(subscriptionRepository, never()).subscribe(any(), any(), any());
	}

	// Tình huống: ringing the bell của an không xác định người dùng thất bại. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi.
	@Test
	void ringingTheBellOfAnUnknownUserFails() {
		when(userRepository.existsById(2)).thenReturn(false);

		assertErrorCode(() -> service.ringUserBell(firebaseUser(), 2), ErrorCode.PROFILE_NOT_FOUND);
	}

	// Tình huống: ringing the bell subscribes không có đang theo dõi. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void ringingTheBellSubscribesWithoutFollowing() {
		when(userRepository.existsById(2)).thenReturn(true);

		assertThat(service.ringUserBell(firebaseUser(), 2).subscribed()).isTrue();

		verify(subscriptionRepository).subscribe(USER_ID, SubscriptionTarget.USER.name(), 2);
	}

	// Tình huống: chỉ thành viên có thể subscribe đến acommunity. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh ngoại lệ hoặc mã lỗi mong đợi, tương tác Mockito.
	@Test
	void onlyMembersCanSubscribeToACommunity() {
		when(communityRepository.findByNameAndActiveTrue("algorithms"))
				.thenReturn(Optional.of(community(COMMUNITY_ID, "algorithms", true, 3)));
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(USER_ID, COMMUNITY_ID))
				.thenReturn(false);

		assertErrorCode(() -> service.subscribeToCommunity(firebaseUser(), "algorithms"), ErrorCode.NOT_A_MEMBER);
		verify(subscriptionRepository, never()).subscribe(any(), any(), any());
	}

	// Tình huống: thành viên subscribes đến acommunity. Thiết lập: thiết lập mock, dữ liệu đầu vào và trạng thái ban đầu trước khi gọi luồng cần kiểm thử. Hành động: thực hiện kịch bản tương ứng trong test. Kỳ vọng: xác minh tương tác Mockito, giá trị, trạng thái hoặc dữ liệu trả về.
	@Test
	void memberSubscribesToACommunity() {
		when(communityRepository.findByNameAndActiveTrue("algorithms"))
				.thenReturn(Optional.of(community(COMMUNITY_ID, "algorithms", true, 3)));
		when(userCommunityRepository.existsByIdUserIdAndIdCommunityIdAndMemberTrue(USER_ID, COMMUNITY_ID))
				.thenReturn(true);

		assertThat(service.subscribeToCommunity(firebaseUser(), "algorithms").subscribed()).isTrue();

		verify(subscriptionRepository).subscribe(USER_ID, SubscriptionTarget.COMMUNITY.name(), COMMUNITY_ID);
	}
}
