package com.devclimb.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.springframework.test.util.ReflectionTestUtils;

import com.devclimb.common.exception.ApiException;
import com.devclimb.common.exception.ErrorCode;
import com.devclimb.common.security.AuthenticatedFirebaseUser;
import com.devclimb.community.Community;
import com.devclimb.community.UserCommunity;
import com.devclimb.user.User;

// Dữ liệu dựng sẵn cho unit test; id do database sinh nên phải gán bằng reflection.
public final class TestData {

	private TestData() {
	}

	public static User user(int id) {
		User user = new User("user" + id + "@example.com", "user" + id, "firebase-" + id, null);
		ReflectionTestUtils.setField(user, "id", id);
		return user;
	}

	public static Community community(int id, String name, boolean isPublic, int maxWarns) {
		Community community = new Community(name, null, isPublic, null, null);
		ReflectionTestUtils.setField(community, "id", id);
		community.changeMaxWarns(maxWarns);
		return community;
	}

	public static UserCommunity membership(int userId, int communityId, boolean owner) {
		return new UserCommunity(userId, communityId, owner);
	}

	public static AuthenticatedFirebaseUser firebaseUser() {
		return new AuthenticatedFirebaseUser("firebase-uid", "user@example.com", "User", null, true, "password");
	}

	public static void assertErrorCode(ThrowingCallable call, ErrorCode expected) {
		assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class,
				exception -> assertThat(exception.getErrorCode()).isEqualTo(expected));
	}
}
