package com.devclimb.home;

import java.util.List;

import com.devclimb.post.PostDTO;

// Bài viết kèm tên, ảnh cộng đồng và danh sách thẻ tag để hiển thị trực tiếp trên Home feed.
public record HomePostItemDTO(
		PostDTO post,
		String communityName,
		String communityImageUrl,
		List<String> tags) {
}
