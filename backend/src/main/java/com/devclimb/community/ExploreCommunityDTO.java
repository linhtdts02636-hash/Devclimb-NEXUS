package com.devclimb.community;

import java.time.Instant;
import java.util.List;

// Một thẻ trên trang khám phá cộng đồng: chỉ gồm thứ thẻ cần hiển thị, không kèm quyền hay vai trò.
public record ExploreCommunityDTO(
		Integer id,
		String name,
		String imageUrl,
		String bannerUrl,
		String shoutout,
		boolean isPublic,
		long memberCount,
		boolean isMember,
		Instant createdAt,
		List<String> tags) {

	public static ExploreCommunityDTO of(CommunityDTO community, List<String> tags) {
		return new ExploreCommunityDTO(community.id(), community.name(), community.imageUrl(), community.bannerUrl(),
				community.shoutout(), community.isPublic(), community.memberCount(), community.membership().isMember(),
				community.createdAt(), tags);
	}
}
