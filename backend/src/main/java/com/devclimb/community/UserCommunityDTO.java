package com.devclimb.community;

import java.util.List;

// Quan hệ của người đang xem với một cộng đồng. permissions chỉ được điền khi tra cứu một cộng đồng; các API danh sách để trống.
public record UserCommunityDTO(boolean isMember, boolean isOwner, boolean isBanned, List<String> permissions) {

	public static UserCommunityDTO of(boolean isMember, boolean isOwner) {
		return new UserCommunityDTO(isMember, isOwner, false, List.of());
	}

	public UserCommunityDTO withPermissions(List<String> permissions) {
		return new UserCommunityDTO(isMember, isOwner, isBanned, permissions);
	}
}
