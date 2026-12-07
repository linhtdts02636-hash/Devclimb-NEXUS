package com.devclimb.user;

// Kết quả tìm người dùng: cố ý không có email để người lạ không dò được email qua ô tìm kiếm.
public record UserSearchResultDTO(Integer id, String name, String imageUrl) {

	public static UserSearchResultDTO from(User user) {
		return new UserSearchResultDTO(user.getId(), user.getName(), user.getImageUrl());
	}
}
